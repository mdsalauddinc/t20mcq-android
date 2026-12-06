package com.t20mcq.app.data.repository

import com.google.gson.Gson
import com.t20mcq.app.data.local.SessionState
import com.t20mcq.app.data.local.SessionStore
import com.t20mcq.app.data.local.dao.T20Dao
import com.t20mcq.app.data.local.entity.*
import com.t20mcq.app.data.remote.T20ApiService
import com.t20mcq.app.data.remote.dto.*
import com.t20mcq.app.util.ExamGrader
import com.t20mcq.app.util.LocalGradeResult
import kotlinx.coroutines.flow.Flow
import retrofit2.Response

sealed class ApiResult<out T> {
    data class Success<T>(val data: T) : ApiResult<T>()
    data class Error(val message: String, val code: Int = 0) : ApiResult<Nothing>()
}

class T20Repository(
    private val api: T20ApiService,
    private val dao: T20Dao,
    private val sessionStore: SessionStore
) {
    private val gson = Gson()

    val sessionFlow: Flow<SessionState> = sessionStore.sessionFlow

    // --- Offline Room Flows ---
    fun observeMcqCategories() = dao.observeMcqCategories()
    fun observeNotesCategories() = dao.observeNotesCategories()
    fun observeModelTestCategories() = dao.observeModelTestCategories()
    fun observeQuestionBankCategories() = dao.observeQuestionBankCategories()
    fun observeMcqSubjects(catId: Int) = dao.observeMcqSubjects(catId)
    fun observeNotesSubjects(catId: Int) = dao.observeNotesSubjects(catId)
    fun observeMcqChapters(subId: Int) = dao.observeMcqChapters(subId)
    fun observeNotesChapters(subId: Int) = dao.observeNotesChapters(subId)
    fun observeDownloadedChapters() = dao.observeDownloadedChapters()
    fun observeMcqQuestions(chapterId: Int) = dao.observeMcqQuestions(chapterId)
    fun observeBookmarkedMcqs() = dao.observeBookmarkedMcqs()
    fun observeNotesByChapter(chapterId: Int) = dao.observeNotesByChapter(chapterId)
    fun observeModelTests(catId: Int) = dao.observeModelTests(catId)
    fun observeQuestionBanks(catId: Int) = dao.observeQuestionBanks(catId)
    fun observeDownloadedQuestionBanks() = dao.observeDownloadedQuestionBanks()
    fun observeQuestionBankQuestions(qbId: Int) = dao.observeQuestionBankQuestions(qbId)
    fun observeBlogs() = dao.observeBlogs()
    fun observeOfflineAttempts() = dao.observeOfflineAttempts()
    fun observeOfflineMcqCount() = dao.observeOfflineMcqCount()
    fun observeOfflineNotesCount() = dao.observeOfflineNotesCount()
    fun observeOfflineQbQuestionCount() = dao.observeOfflineQbQuestionCount()

    // --- Auth ---
    suspend fun login(identifier: String, password: String): ApiResult<UserDto> = safeCall {
        val resp = api.login(LoginRequest(identifier.trim(), password))
        val body = parseBodyOrError(resp)
        val token = body.token ?: return@safeCall ApiResult.Error("Missing login token from server.")
        val user = body.user ?: return@safeCall ApiResult.Error("Missing user profile from server.")
        sessionStore.saveSession(token, user)
        // Refresh catalog permissions for the newly logged-in user
        runCatching { syncCatalog() }
        ApiResult.Success(user)
    }

    suspend fun register(
        name: String,
        identifier: String,
        password: String,
        confirmPassword: String,
        referral: String?
    ): ApiResult<UserDto> = safeCall {
        val resp = api.register(
            RegisterRequest(
                name = name.trim(),
                identifier = identifier.trim(),
                password = password,
                passwordConfirmation = confirmPassword,
                referral = referral?.trim()?.takeIf { it.isNotEmpty() }
            )
        )
        val body = parseBodyOrError(resp)
        val token = body.token ?: return@safeCall ApiResult.Error("Missing token after registration.")
        val user = body.user ?: return@safeCall ApiResult.Error("Missing user profile.")
        sessionStore.saveSession(token, user)
        runCatching { syncCatalog() }
        ApiResult.Success(user)
    }

    suspend fun logout() {
        runCatching { api.logout() }
        sessionStore.clearSession()
        // Re-sync catalog as guest if online so lock statuses update cleanly
        runCatching { syncCatalog() }
    }

    suspend fun refreshProfile(): ApiResult<UserDto> = safeCall {
        val resp = api.me()
        val body = parseBodyOrError(resp)
        val user = body.user ?: return@safeCall ApiResult.Error("Unable to load profile.")
        sessionStore.updateUser(user)
        ApiResult.Success(user)
    }

    // --- Home & Online Feeds ---
    suspend fun fetchHome(): ApiResult<HomeResponse> = safeCall {
        val body = parseBodyOrError(api.home())
        body.user?.let { sessionStore.updateUser(it) }
        ApiResult.Success(body)
    }

    suspend fun fetchTopScorers(period: String): ApiResult<List<ScorerDto>> = safeCall {
        val body = parseBodyOrError(api.topScorers(period = period))
        ApiResult.Success(body.data)
    }

    suspend fun fetchVideos(subjectId: Int? = null): ApiResult<List<VideoDto>> = safeCall {
        val body = parseBodyOrError(api.videos(subjectId))
        ApiResult.Success(body.data)
    }

    suspend fun fetchCourses(): ApiResult<List<CourseDto>> = safeCall {
        val body = parseBodyOrError(api.courses())
        ApiResult.Success(body.data)
    }

    suspend fun fetchUserDashboard(): ApiResult<UserDashboardResponse> = safeCall {
        val body = parseBodyOrError(api.userDashboard())
        body.user?.let { sessionStore.updateUser(it) }
        ApiResult.Success(body)
    }

    // --- Full Offline Sync Engine ---
    suspend fun syncCatalog(): ApiResult<SyncCatalogResponse> = safeCall {
        val body = parseBodyOrError(api.syncCatalog())

        val downloadedChIds = dao.getDownloadedChapterIds().toSet()
        val downloadedMtIds = dao.getDownloadedModelTestIds().toSet()
        val downloadedQbIds = dao.getDownloadedQuestionBankIds().toSet()

        dao.insertCategories(body.categories.map {
            CategoryEntity(it.id, it.name, it.slug, it.image, it.description, it.mcq, it.modelTest, it.liveExam, it.questionBank, it.video, it.notes, it.parentId)
        })
        dao.insertSubjects(body.subjects.map {
            SubjectEntity(it.id, it.name, it.slug, it.image, it.description, it.mcq, it.modelTest, it.liveExam, it.questionBank, it.video, it.notes, it.parentId)
        })
        dao.clearCategorySubjects()
        dao.insertCategorySubjects(body.categorySubject.map {
            CategorySubjectEntity(it.categoryId, it.subjectId)
        })
        dao.insertChapters(body.chapters.map {
            ChapterEntity(
                id = it.id,
                subjectId = it.subjectId,
                name = it.name,
                slug = it.slug,
                description = it.description,
                mcq = it.mcq,
                notes = it.notes,
                mcqCount = it.mcqCount,
                notesCount = it.notesCount,
                isLocked = it.isLocked,
                isDownloaded = downloadedChIds.contains(it.id)
            )
        })
        dao.insertModelTests(body.modelTests.map {
            ModelTestEntity(
                id = it.id,
                categoryId = it.categoryId,
                name = it.name,
                slug = it.slug,
                description = it.description,
                marks = it.marks,
                duration = it.duration,
                questionCount = it.questionCount,
                isLocked = it.isLocked,
                isDownloaded = downloadedMtIds.contains(it.id)
            )
        })
        dao.insertQuestionBanks(body.questionBanks.map {
            QuestionBankEntity(
                id = it.id,
                categoryId = it.categoryId,
                name = it.name,
                slug = it.slug,
                description = it.description,
                questionCount = it.questionCount,
                isLocked = it.isLocked,
                isDownloaded = downloadedQbIds.contains(it.id)
            )
        })

        sessionStore.updateLastSynced(body.syncedAt)
        ApiResult.Success(body)
    }

    suspend fun downloadChapterForOffline(chapterId: Int): ApiResult<Int> = safeCall {
        val body = parseBodyOrError(api.syncChapter(chapterId))
        val bookmarkedIds = dao.getBookmarkedMcqIds().toSet()

        dao.insertMcqQuestions(body.mcqs.map {
            McqQuestionEntity(
                id = it.id,
                chapterId = it.chapterId ?: chapterId,
                question = it.question,
                answer1 = it.answer1,
                answer2 = it.answer2,
                answer3 = it.answer3,
                answer4 = it.answer4,
                correctAnswer = it.correctAnswer,
                explanation = it.explanation,
                title = it.title,
                html = it.html,
                isBookmarked = bookmarkedIds.contains(it.id)
            )
        })
        dao.insertNotes(body.notes.map {
            NoteEntity(it.id, it.chapterId, it.title, it.html, it.updatedAt)
        })
        dao.markChaptersDownloaded(listOf(chapterId))
        ApiResult.Success(body.mcqs.size + body.notes.size)
    }

    suspend fun downloadSubjectForOffline(subjectId: Int): ApiResult<Int> = safeCall {
        val body = parseBodyOrError(api.syncSubject(subjectId))
        val bookmarkedIds = dao.getBookmarkedMcqIds().toSet()

        dao.insertMcqQuestions(body.mcqs.map {
            McqQuestionEntity(
                id = it.id,
                chapterId = it.chapterId ?: 0,
                question = it.question,
                answer1 = it.answer1,
                answer2 = it.answer2,
                answer3 = it.answer3,
                answer4 = it.answer4,
                correctAnswer = it.correctAnswer,
                explanation = it.explanation,
                title = it.title,
                html = it.html,
                isBookmarked = bookmarkedIds.contains(it.id)
            )
        })
        dao.insertNotes(body.notes.map {
            NoteEntity(it.id, it.chapterId, it.title, it.html, it.updatedAt)
        })
        if (body.unlockedChapterIds.isNotEmpty()) {
            dao.markChaptersDownloaded(body.unlockedChapterIds)
        }
        ApiResult.Success(body.mcqs.size + body.notes.size)
    }

    suspend fun downloadModelTestForOffline(modelTestId: Int): ApiResult<List<ModelTestQuestionEntity>> = safeCall {
        val body = parseBodyOrError(api.syncModelTest(modelTestId))
        val entities = body.questions.map {
            ModelTestQuestionEntity(
                id = it.id,
                modelTestId = it.modelTestId ?: modelTestId,
                question = it.question,
                answer1 = it.answer1,
                answer2 = it.answer2,
                answer3 = it.answer3,
                answer4 = it.answer4,
                correctAnswer = it.correctAnswer,
                explanation = it.explanation,
                title = it.title,
                html = it.html
            )
        }
        dao.insertModelTestQuestions(entities)
        dao.markModelTestDownloaded(modelTestId)
        ApiResult.Success(entities)
    }

    suspend fun downloadQuestionBankForOffline(qbId: Int): ApiResult<Int> = safeCall {
        val body = parseBodyOrError(api.syncQuestionBank(qbId))
        dao.insertQuestionBankQuestions(body.questions.map {
            QuestionBankQuestionEntity(
                id = it.id,
                questionBankId = it.questionBankId ?: qbId,
                question = it.question,
                answer1 = it.answer1,
                answer2 = it.answer2,
                answer3 = it.answer3,
                answer4 = it.answer4,
                correctAnswer = it.correctAnswer,
                explanation = it.explanation,
                title = it.title,
                html = it.html
            )
        })
        dao.markQuestionBankDownloaded(qbId)
        ApiResult.Success(body.questions.size)
    }

    suspend fun syncBlogsForOffline(): ApiResult<Int> = safeCall {
        val body = parseBodyOrError(api.syncBlogs(50))
        dao.insertBlogs(body.data.map {
            BlogEntity(it.id, it.title, it.slug, it.body, it.image, it.createdAt)
        })
        ApiResult.Success(body.data.size)
    }

    // --- Offline Local Actions (Zero Internet Needed) ---
    suspend fun toggleBookmark(questionId: Int, current: Boolean) {
        dao.setMcqBookmarked(questionId, !current)
    }

    suspend fun getLocalModelTest(modelTestId: Int): Pair<ModelTestEntity?, List<ModelTestQuestionEntity>> {
        return dao.getModelTestById(modelTestId) to dao.getModelTestQuestions(modelTestId)
    }

    suspend fun generateOfflineSelfTest(
        chapterIds: List<Int>,
        qbIds: List<Int>,
        questionCount: Int
    ): List<QuestionDto> {
        val pool = mutableListOf<QuestionDto>()
        if (chapterIds.isNotEmpty()) {
            val mcqs = dao.getRandomMcqsByChapters(chapterIds, questionCount)
            pool += mcqs.map {
                QuestionDto(
                    id = it.id,
                    chapterId = it.chapterId,
                    question = it.question,
                    answer1 = it.answer1,
                    answer2 = it.answer2,
                    answer3 = it.answer3,
                    answer4 = it.answer4,
                    correctAnswer = it.correctAnswer,
                    explanation = it.explanation,
                    title = it.title,
                    html = it.html
                )
            }
        }
        if (qbIds.isNotEmpty()) {
            val qbs = dao.getRandomQbQuestions(qbIds, questionCount)
            pool += qbs.map {
                QuestionDto(
                    id = it.id + 1_000_000, // avoid ID collisions between mcq & qb in mixed self-test
                    questionBankId = it.questionBankId,
                    question = it.question,
                    answer1 = it.answer1,
                    answer2 = it.answer2,
                    answer3 = it.answer3,
                    answer4 = it.answer4,
                    correctAnswer = it.correctAnswer,
                    explanation = it.explanation,
                    title = it.title,
                    html = it.html
                )
            }
        }
        return pool.shuffled().take(questionCount)
    }

    suspend fun gradeAndSaveOfflineAttempt(
        type: String,
        refId: Int,
        title: String,
        questions: List<QuestionDto>,
        selectedAnswers: Map<Int, String>,
        negativeMarksPct: Int,
        timeTakenSeconds: Int
    ): LocalGradeResult {
        val correctMap = questions.associate { it.id to it.correctAnswer }
        val result = ExamGrader.grade(correctMap, selectedAnswers, negativeMarksPct)
        dao.insertOfflineAttempt(
            OfflineAttemptEntity(
                type = type,
                refId = refId,
                title = title,
                totalQuestions = result.totalQuestions,
                correctAnswers = result.correct,
                wrongAnswers = result.wrong,
                skippedQuestions = result.skipped,
                negativeMarksPct = negativeMarksPct,
                score = result.score,
                percentage = result.percentage,
                timeTakenSeconds = timeTakenSeconds
            )
        )
        return result
    }

    // --- Live Exams (Online Only) ---
    suspend fun fetchLiveExamCategories(): ApiResult<List<LiveExamCategoryDto>> = safeCall {
        ApiResult.Success(parseBodyOrError(api.liveExamCategories()).data)
    }

    suspend fun fetchLiveExamSubjects(categoryId: Int): ApiResult<List<LiveExamSubjectDto>> = safeCall {
        ApiResult.Success(parseBodyOrError(api.liveExamSubjects(categoryId)).data)
    }

    suspend fun fetchLiveExamsList(subjectId: Int): ApiResult<LiveExamListResponse> = safeCall {
        ApiResult.Success(parseBodyOrError(api.liveExamsList(subjectId)))
    }

    suspend fun startLiveExam(slug: String): ApiResult<StartLiveExamResponse> = safeCall {
        ApiResult.Success(parseBodyOrError(api.startLiveExam(slug)))
    }

    suspend fun submitLiveExam(
        liveExamId: Int,
        answers: Map<Int, String>,
        timeTakenSeconds: Int
    ): ApiResult<SubmitLiveExamResponse> = safeCall {
        val stringKeyAnswers = answers.mapKeys { it.key.toString() }
        ApiResult.Success(
            parseBodyOrError(api.submitLiveExam(SubmitLiveExamRequest(liveExamId, stringKeyAnswers, timeTakenSeconds)))
        )
    }

    suspend fun fetchLiveExamResult(slug: String): ApiResult<LiveExamResultResponse> = safeCall {
        ApiResult.Success(parseBodyOrError(api.liveExamResult(slug)))
    }

    suspend fun fetchLiveExamMeritList(slug: String): ApiResult<LiveExamMeritResponse> = safeCall {
        ApiResult.Success(parseBodyOrError(api.liveExamMeritList(slug)))
    }

    // --- Safe HTTP Helpers ---
    private suspend fun <T> safeCall(block: suspend () -> ApiResult<T>): ApiResult<T> {
        return try {
            block()
        } catch (e: ApiHttpException) {
            ApiResult.Error(e.message ?: "Request failed.", e.code)
        } catch (e: Exception) {
            val msg = when {
                e.message?.contains("Unable to resolve host", ignoreCase = true) == true ->
                    "No internet connection. Use Offline Mode for MCQs, Notes, Model Tests, Question Bank & Self Tests."
                else -> e.localizedMessage ?: "Network error occurred."
            }
            ApiResult.Error(msg)
        }
    }

    private fun <T> parseBodyOrError(response: Response<T>): T {
        if (response.isSuccessful) {
            val body = response.body()
            if (body != null) return body
        }
        val rawErr = runCatching { response.errorBody()?.string() }.getOrNull()
        val parsedMsg = rawErr?.let {
            runCatching { gson.fromJson(it, BasicResponse::class.java)?.message }.getOrNull()
        }
        throw ApiHttpException(
            message = parsedMsg?.takeIf { it.isNotBlank() } ?: "Server returned HTTP ${response.code()}",
            code = response.code()
        )
    }

    private class ApiHttpException(message: String, val code: Int) : Exception(message)
}
