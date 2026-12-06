package com.t20mcq.app.data.repository

import com.google.gson.Gson
import com.t20mcq.app.data.local.DemoDataSeeder
import com.t20mcq.app.data.local.SessionState
import com.t20mcq.app.data.local.SessionStore
import com.t20mcq.app.data.local.dao.T20Dao
import com.t20mcq.app.data.local.entity.*
import com.t20mcq.app.data.remote.T20ApiService
import com.t20mcq.app.data.remote.dto.*
import com.t20mcq.app.util.ExamGrader
import com.t20mcq.app.util.HtmlHelper
import com.t20mcq.app.util.LocalGradeResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext
import retrofit2.Response

sealed class ApiResult<out T> {
    data class Success<T>(val data: T) : ApiResult<T>()
    data class Error(val message: String, val code: Int = 0) : ApiResult<Nothing>()
}

data class AutoSyncStatus(
    val isSyncing: Boolean = false,
    val isLiveApiConnected: Boolean = false,
    val label: String = "Offline Ready"
)

class T20Repository(
    private val api: T20ApiService,
    private val dao: T20Dao,
    private val sessionStore: SessionStore
) {
    private val gson = Gson()
    private val syncMutex = Mutex()

    private val _syncStatus = MutableStateFlow(AutoSyncStatus())
    val syncStatus: StateFlow<AutoSyncStatus> = _syncStatus.asStateFlow()

    val sessionFlow: Flow<SessionState> = sessionStore.sessionFlow

    // --- Offline Room Flows (Always instant, zero internet needed) ---
    fun observeMcqCategories() = dao.observeMcqCategories()
    fun observeNotesCategories() = dao.observeNotesCategories()
    fun observeModelTestCategories() = dao.observeModelTestCategories()
    fun observeQuestionBankCategories() = dao.observeQuestionBankCategories()
    fun observeMcqSubjects(catId: Int) = dao.observeMcqSubjects(catId)
    fun observeNotesSubjects(catId: Int) = dao.observeNotesSubjects(catId)
    fun observeMcqChapters(subId: Int) = dao.observeMcqChapters(subId)
    fun observeNotesChapters(subId: Int) = dao.observeNotesChapters(subId)
    fun observeReadyChapters() = dao.observeReadyChapters()
    fun observeMcqQuestions(chapterId: Int) = dao.observeMcqQuestions(chapterId)
    fun observeBookmarkedMcqs() = dao.observeBookmarkedMcqs()
    fun observeNotesByChapter(chapterId: Int) = dao.observeNotesByChapter(chapterId)
    fun observeModelTests(catId: Int) = dao.observeModelTests(catId)
    fun observeQuestionBanks(catId: Int) = dao.observeQuestionBanks(catId)
    fun observeReadyQuestionBanks() = dao.observeReadyQuestionBanks()
    fun observeQuestionBankQuestions(qbId: Int) = dao.observeQuestionBankQuestions(qbId)
    fun observeBlogs() = dao.observeBlogs()
    fun observeCorrectionPosts() = dao.observeCorrectionPosts()
    fun observeOfflineAttempts() = dao.observeOfflineAttempts()
    fun observeRevisionByStatus(status: String) = dao.observeRevisionByStatus(status)
    fun observeRevisionCount(status: String) = dao.observeRevisionCount(status)
    fun observeOfflineMcqCount() = dao.observeOfflineMcqCount()

    /**
     * Runs automatically on app launch & after login.
     * - If mobile-api is live on cPanel: switches to LIVE mode and automatically syncs
     *   catalog + unlocked chapters/notes/model tests/question banks in the background
     *   (no manual "Save Offline" click ever needed!).
     * - If mobile-api is NOT uploaded yet: seeds rich T20MCQ demo data into Room SQLite
     *   so you can test every single online & offline feature right away!
     */
    suspend fun initializeAndAutoSync(isOnline: Boolean) = withContext(Dispatchers.IO) {
        if (!syncMutex.tryLock()) return@withContext
        try {
            if (!isOnline) {
                DemoDataSeeder.seedIfEmpty(dao)
                _syncStatus.value = AutoSyncStatus(isSyncing = false, isLiveApiConnected = !sessionStore.isDemoModeSync(), label = "Offline Ready")
                return@withContext
            }

            // Probe live cPanel mobile-api
            val apiReachable = runCatching {
                val h = api.health()
                h.isSuccessful && h.body()?.ok == true
            }.getOrDefault(false)

            if (!apiReachable) {
                // Demo Preview Mode: seed rich sample data into Room so full app works offline & online!
                DemoDataSeeder.seedIfEmpty(dao)
                sessionStore.setDemoMode(true)
                _syncStatus.value = AutoSyncStatus(
                    isSyncing = false,
                    isLiveApiConnected = false,
                    label = "Demo Mode (Offline Ready)"
                )
                return@withContext
            }

            // Live API is connected! If previously in Demo mode, wipe demo rows cleanly first.
            _syncStatus.value = AutoSyncStatus(isSyncing = true, isLiveApiConnected = true, label = "Syncing live t20mcq.com...")
            if (sessionStore.isDemoModeSync()) {
                clearAllContentTables()
                sessionStore.setDemoMode(false)
                if (sessionStore.getTokenSync() == "DEMO_LOCAL_TOKEN") {
                    sessionStore.clearSession()
                }
            }

            // 1. Sync catalog
            val catalogResp = runCatching { api.syncCatalog() }.getOrNull()
            if (catalogResp != null && catalogResp.isSuccessful && catalogResp.body()?.ok == true) {
                storeCatalog(catalogResp.body()!!)
            }

            // 2. Sync blogs & corrections automatically
            runCatching {
                val b = api.syncBlogs()
                if (b.isSuccessful && b.body()?.ok == true) {
                    dao.insertBlogs(b.body()!!.data.map { BlogEntity(it.id, it.title, it.slug, it.body, it.image, it.createdAt) })
                }
            }
            runCatching {
                val c = api.corrections()
                if (c.isSuccessful && c.body()?.ok == true) {
                    dao.insertCorrectionPosts(c.body()!!.data.map { CorrectionPostEntity(it.id, it.title, it.body, it.examTopic, it.createdAt) })
                }
            }

            // 3. AUTOMATIC background sync of all unlocked chapters, model tests & question banks
            val pendingChapters = dao.getPendingUnlockedChapterIds()
            val pendingTests = dao.getPendingUnlockedModelTestIds()
            val pendingQbs = dao.getPendingUnlockedQuestionBankIds()
            val totalTasks = pendingChapters.size + pendingTests.size + pendingQbs.size
            var done = 0

            for (chId in pendingChapters) {
                done++
                _syncStatus.value = AutoSyncStatus(true, true, "Auto-syncing offline ($done/$totalTasks)...")
                syncSingleChapterInternal(chId)
            }
            for (mtId in pendingTests) {
                done++
                _syncStatus.value = AutoSyncStatus(true, true, "Auto-syncing offline ($done/$totalTasks)...")
                syncSingleModelTestInternal(mtId)
            }
            for (qbId in pendingQbs) {
                done++
                _syncStatus.value = AutoSyncStatus(true, true, "Auto-syncing offline ($done/$totalTasks)...")
                syncSingleQuestionBankInternal(qbId)
            }

            _syncStatus.value = AutoSyncStatus(isSyncing = false, isLiveApiConnected = true, label = "Synced • Offline Ready")
        } finally {
            syncMutex.unlock()
        }
    }

    private suspend fun clearAllContentTables() {
        dao.clearMcqQuestions()
        dao.clearNotes()
        dao.clearChapters()
        dao.clearCategorySubjects()
        dao.clearSubjects()
        dao.clearModelTestQuestions()
        dao.clearModelTests()
        dao.clearQuestionBankQuestions()
        dao.clearQuestionBanks()
        dao.clearCategories()
        dao.clearBlogs()
        dao.clearCorrectionPosts()
    }

    private suspend fun storeCatalog(body: SyncCatalogResponse) {
        val syncedCh = dao.getSyncedChapterIds().toSet()
        val syncedMt = dao.getSyncedModelTestIds().toSet()
        val syncedQb = dao.getSyncedQuestionBankIds().toSet()

        dao.insertCategories(body.categories.map {
            CategoryEntity(it.id, it.name, it.slug, it.image, it.description, it.mcq, it.modelTest, it.liveExam, it.questionBank, it.video, it.notes, it.parentId)
        })
        dao.insertSubjects(body.subjects.map {
            SubjectEntity(it.id, it.name, it.slug, it.image, it.description, it.mcq, it.modelTest, it.liveExam, it.questionBank, it.video, it.notes, it.parentId)
        })
        dao.clearCategorySubjects()
        dao.insertCategorySubjects(body.categorySubject.map { CategorySubjectEntity(it.categoryId, it.subjectId) })
        dao.insertChapters(body.chapters.map {
            ChapterEntity(it.id, it.subjectId, it.name, it.slug, it.description, it.mcq, it.notes, it.mcqCount, it.notesCount, it.isLocked, syncedCh.contains(it.id))
        })
        dao.insertModelTests(body.modelTests.map {
            ModelTestEntity(it.id, it.categoryId, it.name, it.slug, it.description, it.marks, it.duration, it.questionCount, it.isLocked, syncedMt.contains(it.id))
        })
        dao.insertQuestionBanks(body.questionBanks.map {
            QuestionBankEntity(it.id, it.categoryId, it.name, it.slug, it.description, it.questionCount, it.isLocked, syncedQb.contains(it.id))
        })
        sessionStore.updateLastSynced(body.syncedAt)
    }

    private suspend fun syncSingleChapterInternal(chapterId: Int) {
        runCatching {
            val resp = api.syncChapter(chapterId)
            if (resp.isSuccessful && resp.body()?.ok == true) {
                val body = resp.body()!!
                val bookmarks = dao.getBookmarkedMcqIds().toSet()
                dao.insertMcqQuestions(body.mcqs.map {
                    McqQuestionEntity(it.id, it.chapterId ?: chapterId, it.question, it.answer1, it.answer2, it.answer3, it.answer4, it.correctAnswer, it.explanation, it.title, it.html, bookmarks.contains(it.id))
                })
                dao.insertNotes(body.notes.map { NoteEntity(it.id, it.chapterId, it.title, it.html, it.updatedAt) })
                dao.markChaptersSynced(listOf(chapterId))
            }
        }
    }

    private suspend fun syncSingleModelTestInternal(mtId: Int) {
        runCatching {
            val resp = api.syncModelTest(mtId)
            if (resp.isSuccessful && resp.body()?.ok == true) {
                dao.insertModelTestQuestions(resp.body()!!.questions.map {
                    ModelTestQuestionEntity(it.id, it.modelTestId ?: mtId, it.question, it.answer1, it.answer2, it.answer3, it.answer4, it.correctAnswer, it.explanation, it.title, it.html)
                })
                dao.markModelTestSynced(mtId)
            }
        }
    }

    private suspend fun syncSingleQuestionBankInternal(qbId: Int) {
        runCatching {
            val resp = api.syncQuestionBank(qbId)
            if (resp.isSuccessful && resp.body()?.ok == true) {
                dao.insertQuestionBankQuestions(resp.body()!!.questions.map {
                    QuestionBankQuestionEntity(it.id, it.questionBankId ?: qbId, it.question, it.answer1, it.answer2, it.answer3, it.answer4, it.correctAnswer, it.explanation, it.title, it.html)
                })
                dao.markQuestionBankSynced(qbId)
            }
        }
    }

    // --- Auth (Live API + Google Session Exchange + Demo Login) ---
    suspend fun loginDemoStudent(): UserDto {
        sessionStore.saveSession("DEMO_LOCAL_TOKEN", DemoDataSeeder.demoUser)
        return DemoDataSeeder.demoUser
    }

    suspend fun login(identifier: String, password: String): ApiResult<UserDto> = safeCall {
        val body = parseBodyOrError(api.login(LoginRequest(identifier.trim(), password)))
        val token = body.token ?: return@safeCall ApiResult.Error("Missing token.")
        val user = body.user ?: return@safeCall ApiResult.Error("Missing user.")
        sessionStore.saveSession(token, user)
        ApiResult.Success(user)
    }

    suspend fun register(name: String, identifier: String, password: String, confirm: String, referral: String?): ApiResult<UserDto> = safeCall {
        val body = parseBodyOrError(api.register(RegisterRequest(name.trim(), identifier.trim(), password, confirm, referral?.trim()?.takeIf { it.isNotEmpty() })))
        val token = body.token ?: return@safeCall ApiResult.Error("Missing token.")
        val user = body.user ?: return@safeCall ApiResult.Error("Missing user.")
        sessionStore.saveSession(token, user)
        ApiResult.Success(user)
    }

    suspend fun exchangeGoogleCookies(cookies: String): ApiResult<UserDto> = safeCall {
        val body = parseBodyOrError(api.exchangeGoogleSession(GoogleSessionRequest(cookies)))
        val token = body.token ?: return@safeCall ApiResult.Error("Google sign-in token not issued.")
        val user = body.user ?: return@safeCall ApiResult.Error("User profile missing.")
        sessionStore.saveSession(token, user)
        ApiResult.Success(user)
    }

    suspend fun logout() {
        runCatching { api.logout() }
        sessionStore.clearSession()
    }

    // --- Home, Courses, Videos & Live Exams (With Demo fallback before cPanel upload) ---
    suspend fun fetchHome(): HomeResponse {
        if (!sessionStore.isDemoModeSync()) {
            val res = runCatching { api.home() }.getOrNull()
            if (res != null && res.isSuccessful && res.body()?.ok == true) {
                res.body()!!.user?.let { sessionStore.updateUser(it) }
                return res.body()!!
            }
        }
        return HomeResponse(
            ok = true,
            counts = PlatformCountsDto(33963, 196, 12, 259, 139),
            todayLiveExams = DemoDataSeeder.demoTodayLiveExams,
            topScorers = DemoDataSeeder.demoTopScorers
        )
    }

    suspend fun fetchCourses(): List<CourseDto> {
        if (!sessionStore.isDemoModeSync()) {
            val res = runCatching { api.courses() }.getOrNull()
            if (res != null && res.isSuccessful && res.body()?.ok == true) return res.body()!!.data
        }
        return DemoDataSeeder.demoCourses
    }

    suspend fun fetchVideos(): List<VideoDto> {
        if (!sessionStore.isDemoModeSync()) {
            val res = runCatching { api.videos() }.getOrNull()
            if (res != null && res.isSuccessful && res.body()?.ok == true) return res.body()!!.data
        }
        return DemoDataSeeder.demoVideos
    }

    suspend fun fetchLiveExamCategories(): List<LiveExamCategoryDto> {
        if (!sessionStore.isDemoModeSync()) {
            val res = runCatching { api.liveExamCategories() }.getOrNull()
            if (res != null && res.isSuccessful && res.body()?.ok == true) return res.body()!!.data
        }
        return listOf(
            LiveExamCategoryDto(1, "লাইভ এডমিশন মডেল টেস্ট", "live-admission", null, 3),
            LiveExamCategoryDto(2, "আবশ্যিক বিষয়সমূহ", "common-subjects", null, 2)
        )
    }

    suspend fun fetchLiveExamSubjects(catId: Int): List<LiveExamSubjectDto> {
        if (!sessionStore.isDemoModeSync()) {
            val res = runCatching { api.liveExamSubjects(catId) }.getOrNull()
            if (res != null && res.isSuccessful && res.body()?.ok == true) return res.body()!!.data
        }
        return listOf(
            LiveExamSubjectDto(5, "বিভাগভিত্তিক বিষয় (Demo)", "gk-live", 2, false),
            LiveExamSubjectDto(1, "মানবিক বিভাগ (Demo)", "arts-live", 1, false),
            LiveExamSubjectDto(6, "বাণিজ্য বিভাগ (Paid)", "biz-live", 1, true)
        )
    }

    suspend fun fetchLiveExamsList(subjectId: Int): LiveExamListResponse {
        if (!sessionStore.isDemoModeSync()) {
            val res = runCatching { api.liveExamsList(subjectId) }.getOrNull()
            if (res != null && res.isSuccessful && res.body()?.ok == true) return res.body()!!
        }
        return LiveExamListResponse(
            ok = true,
            syllabus = "<h3>সাপ্তাহিক লাইভ এক্সাম সিলেবাস</h3><p>বাংলা ১ম পত্র, English Grammar, ICT অধ্যায় ১–৩ এবং সাম্প্রতিক সাধারণ জ্ঞান।</p>",
            today = DemoDataSeeder.demoTodayLiveExams,
            upcoming = listOf(
                LiveExamDto(510, "আগামীকালের স্পেশাল লাইভ এক্সাম - 27", "demo-upcoming-27", "পূর্ণাঙ্গ রিভিশন টেস্ট", 50, 30, 25, 20, "Tomorrow", subjectId, "সাধারণ জ্ঞান", 50, 0, false, false)
            ),
            archive = listOf(
                LiveExamDto(509, "সাধারণ জ্ঞান - 25 (গতকালের এক্সাম)", "demo-archive-25", "প্রশ্ন ও মেরিট লিস্ট প্রকাশিত", 20, 12, 25, 10, "Yesterday", subjectId, "সাধারণ জ্ঞান", 5, 480, false, true, 16.5)
            )
        )
    }

    suspend fun startLiveExam(slug: String): ApiResult<StartLiveExamResponse> {
        if (sessionStore.isDemoModeSync() || slug.startsWith("demo-")) {
            val exam = DemoDataSeeder.demoTodayLiveExams.find { it.slug == slug } ?: DemoDataSeeder.demoTodayLiveExams.first()
            return ApiResult.Success(StartLiveExamResponse(ok = true, liveExam = exam, questions = DemoDataSeeder.demoLiveExamQuestions, elapsed = 0))
        }
        return safeCall { ApiResult.Success(parseBodyOrError(api.startLiveExam(slug))) }
    }

    suspend fun submitLiveExam(liveExamId: Int, answers: Map<Int, String>, timeTaken: Int): ApiResult<SubmitLiveExamResponse> {
        if (sessionStore.isDemoModeSync() || liveExamId in 500..520) {
            return ApiResult.Success(SubmitLiveExamResponse(ok = true, message = "Demo Live Exam submitted! On live t20mcq.com, results & merit list publish the next day.", attemptId = 9001))
        }
        return safeCall {
            ApiResult.Success(parseBodyOrError(api.submitLiveExam(SubmitLiveExamRequest(liveExamId, answers.mapKeys { it.key.toString() }, timeTaken))))
        }
    }

    suspend fun fetchLiveExamMeritList(slug: String): ApiResult<LiveExamMeritResponse> {
        if (sessionStore.isDemoModeSync() || slug.startsWith("demo-")) {
            return ApiResult.Success(
                LiveExamMeritResponse(
                    ok = true,
                    published = true,
                    myRank = 4,
                    meritList = listOf(
                        LiveExamMeritRowDto(1, 101, "Samira Sanom", 19.25, 19, 1, 412),
                        LiveExamMeritRowDto(2, 102, "Martin Luther Fernandez", 18.50, 19, 2, 460),
                        LiveExamMeritRowDto(3, 103, "Samia Akter", 17.75, 18, 1, 495),
                        LiveExamMeritRowDto(4, 999, "Demo Student (T20MCQ)", 16.50, 17, 2, 510)
                    )
                )
            )
        }
        return safeCall { ApiResult.Success(parseBodyOrError(api.liveExamMeritList(slug))) }
    }

    // --- Offline Study Actions (100% Local SQLite — Zero Internet Needed) ---
    suspend fun searchOffline(query: String): List<McqQuestionEntity> = dao.searchMcqsOffline(query)

    suspend fun toggleBookmark(questionId: Int, current: Boolean) = dao.setMcqBookmarked(questionId, !current)

    suspend fun recordPracticeAnswer(
        prefix: String,
        questionId: Int,
        question: String?,
        a1: String?, a2: String?, a3: String?, a4: String?,
        correctAnswer: String?,
        selectedAnswer: String,
        explanation: String?
    ) {
        val status = if (correctAnswer?.trim() == selectedAnswer.trim()) "CORRECT" else "INCORRECT"
        dao.upsertRevisionAnswer(
            RevisionAnswerEntity(
                questionKey = "${prefix}_$questionId",
                status = status,
                question = HtmlHelper.toPlainText(question),
                answer1 = a1, answer2 = a2, answer3 = a3, answer4 = a4,
                correctAnswer = correctAnswer,
                selectedAnswer = selectedAnswer,
                explanation = explanation
            )
        )
    }

    suspend fun getLocalModelTest(modelTestId: Int): Pair<ModelTestEntity?, List<ModelTestQuestionEntity>> {
        return dao.getModelTestById(modelTestId) to dao.getModelTestQuestions(modelTestId)
    }

    suspend fun generateOfflineSelfTest(chapterIds: List<Int>, qbIds: List<Int>, count: Int): List<QuestionDto> {
        val pool = mutableListOf<QuestionDto>()
        if (chapterIds.isNotEmpty()) {
            pool += dao.getRandomMcqsByChapters(chapterIds, count).map {
                QuestionDto(it.id, it.chapterId, null, null, it.question, it.answer1, it.answer2, it.answer3, it.answer4, it.correctAnswer, it.explanation, it.title, it.html)
            }
        }
        if (qbIds.isNotEmpty()) {
            pool += dao.getRandomQbQuestions(qbIds, count).map {
                QuestionDto(it.id + 1_000_000, null, null, it.questionBankId, it.question, it.answer1, it.answer2, it.answer3, it.answer4, it.correctAnswer, it.explanation, it.title, it.html)
            }
        }
        return pool.shuffled().take(count)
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
        val result = ExamGrader.grade(questions.associate { it.id to it.correctAnswer }, selectedAnswers, negativeMarksPct)

        // Save attempt history
        dao.insertOfflineAttempt(
            OfflineAttemptEntity(
                type = type, refId = refId, title = title,
                totalQuestions = result.totalQuestions, correctAnswers = result.correct,
                wrongAnswers = result.wrong, skippedQuestions = result.skipped,
                negativeMarksPct = negativeMarksPct, score = result.score,
                percentage = result.percentage, timeTakenSeconds = timeTakenSeconds
            )
        )

        // Update Revision (Correct / Incorrect / Skipped) automatically for every question!
        val revRows = questions.map { q ->
            val picked = selectedAnswers[q.id]
            val st = when {
                picked == null -> "SKIPPED"
                q.correctAnswer?.trim() == picked.trim() -> "CORRECT"
                else -> "INCORRECT"
            }
            RevisionAnswerEntity(
                questionKey = "${type}_${q.id}",
                status = st,
                question = HtmlHelper.toPlainText(q.question),
                answer1 = q.answer1, answer2 = q.answer2, answer3 = q.answer3, answer4 = q.answer4,
                correctAnswer = q.correctAnswer, selectedAnswer = picked, explanation = q.explanation
            )
        }
        dao.upsertRevisionAnswers(revRows)

        return result
    }

    private suspend fun <T> safeCall(block: suspend () -> ApiResult<T>): ApiResult<T> {
        return try {
            block()
        } catch (e: ApiHttpException) {
            ApiResult.Error(e.message ?: "Request failed.", e.code)
        } catch (e: Exception) {
            ApiResult.Error("Server unreachable. Make sure mobile-api is uploaded to cPanel or use Demo Mode.")
        }
    }

    private fun <T> parseBodyOrError(response: Response<T>): T {
        if (response.isSuccessful && response.body() != null) return response.body()!!
        val rawErr = runCatching { response.errorBody()?.string() }.getOrNull()
        val parsedMsg = rawErr?.let { runCatching { gson.fromJson(it, BasicResponse::class.java)?.message }.getOrNull() }
        throw ApiHttpException(parsedMsg?.takeIf { it.isNotBlank() } ?: "Server error (${response.code()})", response.code())
    }

    private class ApiHttpException(message: String, val code: Int) : Exception(message)
}
