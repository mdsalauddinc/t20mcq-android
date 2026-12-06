package com.t20mcq.app.data.repository

import com.google.gson.Gson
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
import kotlinx.coroutines.delay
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
    val isLiveConnected: Boolean = false,
    val isInitialDownload: Boolean = false,
    val percent: Int = 0,
    val completedItems: Int = 0,
    val totalItems: Int = 0,
    val errorMessage: String? = null,
    val label: String = "Ready"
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
    fun observeCachedHome(): Flow<HomeResponse?> = sessionStore.cachedHomeFlow

    // --- Offline Room Flows (100% Real Synced Data — Zero Dummy Data) ---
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

    // --- Live MCQ Offline Room Flows ---
    fun observeLiveExamSubjects() = dao.observeLiveExamSubjects()
    fun observeTodayLiveExams(subjectId: Int) = dao.observeLiveExamsByBucket(subjectId, "TODAY")
    fun observeLiveExamRoutine(subjectId: Int) = dao.observeLiveExamRoutine(subjectId)
    fun observeArchiveLiveExams(subjectId: Int) = dao.observeLiveExamsByBucket(subjectId, "ARCHIVE")
    fun observeLiveExamQuestions(examId: Int) = dao.observeLiveExamQuestions(examId)
    fun observeFavouriteLiveExamQuestions(subjectId: Int) = dao.observeFavouriteLiveExamQuestions(subjectId)
    fun observeLiveExamMeritRows(examId: Int) = dao.observeLiveExamMeritRows(examId)

    suspend fun toggleLiveExamFavourite(questionId: Int, currentFav: Boolean) {
        dao.setLiveExamQuestionFavourite(questionId, !currentFav)
    }

    suspend fun getArchiveExamQuestionsSync(examId: Int): List<LiveExamQuestionEntity> {
        return dao.getLiveExamQuestionsSync(examId)
    }

    /**
     * Automatically connects to live https://t20mcq.com/mobile-api/ and syncs
     * catalog + all unlocked MCQs, Notes, Model Tests, Question Banks, Blogs & Corrections
     * into Room SQLite in the background so the entire app works offline automatically.
     */
    suspend fun initializeAndAutoSync(isOnline: Boolean) = withContext(Dispatchers.IO) {
        if (!isOnline) {
            _syncStatus.value = AutoSyncStatus(isSyncing = false, isLiveConnected = false, errorMessage = null, label = "Offline Mode")
            return@withContext
        }
        if (!syncMutex.tryLock()) return@withContext
        try {
            val isFirstRun = dao.getCategoryCount() == 0
            _syncStatus.value = AutoSyncStatus(
                isSyncing = true,
                isLiveConnected = false,
                isInitialDownload = isFirstRun,
                percent = 5,
                label = "Connecting to t20mcq.com..."
            )

            val healthOk = runCatching {
                val h = api.health()
                h.isSuccessful && h.body()?.ok == true
            }.getOrDefault(false)

            if (!healthOk) {
                _syncStatus.value = AutoSyncStatus(
                    isSyncing = false,
                    isLiveConnected = false,
                    isInitialDownload = false,
                    percent = 0,
                    errorMessage = "Could not connect to t20mcq.com. Check your internet connection and tap Retry.",
                    label = "Connection Failed"
                )
                return@withContext
            }

            // 1. Sync catalog (10% -> 20%)
            _syncStatus.value = AutoSyncStatus(true, true, isFirstRun, percent = 12, label = "Downloading categories & subjects...")
            val catalogResp = runCatching { api.syncCatalog() }.getOrNull()
            if (catalogResp != null && catalogResp.isSuccessful && catalogResp.body()?.ok == true) {
                storeCatalog(catalogResp.body()!!)
            } else {
                _syncStatus.value = AutoSyncStatus(
                    isSyncing = false,
                    isLiveConnected = false,
                    isInitialDownload = false,
                    percent = 0,
                    errorMessage = "Connected to server, but catalog sync failed. Please tap Retry.",
                    label = "Sync Error"
                )
                return@withContext
            }

            // 2. Sync Home (Today's Live Exams & Top Scorers), Live MCQ catalog, blogs & corrections (20% -> 30%)
            _syncStatus.value = AutoSyncStatus(true, true, isFirstRun, percent = 18, label = "Downloading Today's Live Exams & Top Scorers...")
            fetchHome()

            _syncStatus.value = AutoSyncStatus(true, true, isFirstRun, percent = 22, label = "Downloading Live MCQ, Routine & Syllabus...")
            syncLiveExamCatalogInternal()
            _syncStatus.value = AutoSyncStatus(true, true, isFirstRun, percent = 28, label = "Downloading Blogs & Corrections...")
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

            // 3. Automatically sync all unlocked archives, chapters, model tests & question banks (30% -> 100%)
            val pendingArchives = dao.getPendingArchiveLiveExamIds()
            val pendingChapters = dao.getPendingUnlockedChapterIds()
            val pendingTests = dao.getPendingUnlockedModelTestIds()
            val pendingQbs = dao.getPendingUnlockedQuestionBankIds()
            val totalTasks = pendingArchives.size + pendingChapters.size + pendingTests.size + pendingQbs.size
            var done = 0

            fun emitProgress(section: String) {
                val pct = if (totalTasks > 0) (30 + ((done.toFloat() / totalTasks) * 70f).toInt()).coerceIn(30, 99) else 100
                _syncStatus.value = AutoSyncStatus(
                    isSyncing = true,
                    isLiveConnected = true,
                    isInitialDownload = isFirstRun && done <= 3,
                    percent = pct,
                    completedItems = done,
                    totalItems = totalTasks,
                    label = "Downloading $section ($done/$totalTasks)"
                )
            }

            for (archId in pendingArchives) {
                done++
                emitProgress("Archive Exams")
                syncSingleArchiveExamInternal(archId)
                delay(140L)
            }

            for (chId in pendingChapters) {
                done++
                emitProgress("MCQs & Notes")
                syncSingleChapterInternal(chId)
                delay(140L)
            }
            for (mtId in pendingTests) {
                done++
                emitProgress("Model Tests")
                syncSingleModelTestInternal(mtId)
                delay(140L)
            }
            for (qbId in pendingQbs) {
                done++
                emitProgress("Question Bank")
                syncSingleQuestionBankInternal(qbId)
                delay(140L)
            }

            _syncStatus.value = AutoSyncStatus(
                isSyncing = false,
                isLiveConnected = true,
                isInitialDownload = false,
                percent = 100,
                completedItems = totalTasks,
                totalItems = totalTasks,
                errorMessage = null,
                label = "Offline Ready • 100%"
            )
        } finally {
            syncMutex.unlock()
        }
    }

    /** Priority on-demand sync if user opens a chapter before background sync reaches it */
    suspend fun ensureChapterLoaded(chapterId: Int, isOnline: Boolean) = withContext(Dispatchers.IO) {
        if (!isOnline) return@withContext
        val syncedIds = dao.getSyncedChapterIds()
        if (!syncedIds.contains(chapterId)) {
            syncSingleChapterInternal(chapterId)
        }
    }

    suspend fun ensureQuestionBankLoaded(qbId: Int, isOnline: Boolean) = withContext(Dispatchers.IO) {
        if (!isOnline) return@withContext
        val syncedIds = dao.getSyncedQuestionBankIds()
        if (!syncedIds.contains(qbId)) {
            syncSingleQuestionBankInternal(qbId)
        }
    }

    suspend fun ensureModelTestLoaded(mtId: Int, isOnline: Boolean) = withContext(Dispatchers.IO) {
        if (!isOnline) return@withContext
        val syncedIds = dao.getSyncedModelTestIds()
        if (!syncedIds.contains(mtId)) {
            syncSingleModelTestInternal(mtId)
        }
    }

    suspend fun ensureLiveExamArchiveLoaded(examId: Int, isOnline: Boolean) = withContext(Dispatchers.IO) {
        if (!isOnline) return@withContext
        val syncedIds = dao.getSyncedArchiveLiveExamIds()
        if (!syncedIds.contains(examId)) {
            syncSingleArchiveExamInternal(examId)
        }
    }

    suspend fun refreshLiveExamCatalogIfOnline(isOnline: Boolean) = withContext(Dispatchers.IO) {
        if (!isOnline) return@withContext
        syncLiveExamCatalogInternal()
    }

    private suspend fun syncLiveExamCatalogInternal() {
        val fastOk = runCatching {
            val leCat = api.syncLiveExamsCatalog()
            if (leCat.isSuccessful && leCat.body()?.ok == true) {
                storeLiveExamCatalog(leCat.body()!!)
                true
            } else false
        }.getOrDefault(false)

        if (fastOk) return

        // Smart fallback for v3.0.0 servers: populate Room from /live-exams/categories -> subjects -> list
        runCatching {
            val catsResp = api.liveExamCategories()
            if (!catsResp.isSuccessful || catsResp.body()?.ok != true) return@runCatching
            val syncedArchives = dao.getSyncedArchiveLiveExamIds().toSet()
            val subjectEntities = mutableListOf<LiveExamSubjectEntity>()
            val examEntities = mutableListOf<LiveExamEntity>()

            for (cat in catsResp.body()!!.data) {
                val subsResp = runCatching { api.liveExamSubjects(cat.id) }.getOrNull() ?: continue
                if (!subsResp.isSuccessful || subsResp.body()?.ok != true) continue
                for (sub in subsResp.body()!!.data) {
                    val listResp = runCatching { api.liveExamsList(sub.id) }.getOrNull()
                    val body = if (listResp?.isSuccessful == true && listResp.body()?.ok == true) listResp.body() else null
                    subjectEntities += LiveExamSubjectEntity(
                        id = sub.id,
                        categoryId = cat.id,
                        name = sub.name,
                        slug = sub.slug,
                        todayExamCount = sub.todayExamCount,
                        isLocked = sub.isLocked,
                        syllabus = body?.syllabus
                    )
                    if (body != null) {
                        fun mapExam(e: LiveExamDto, bucket: String) = LiveExamEntity(
                            id = e.id, subjectId = sub.id, topic = e.topic, slug = e.slug,
                            description = e.description, marks = e.marks, passingMarks = e.passingMarks,
                            negativeMarks = e.negativeMarks, duration = e.duration, liveAt = e.liveAt,
                            bucket = bucket, questionsCount = e.questionsCount, isLocked = e.isLocked,
                            hasAttempted = e.hasAttempted, attemptScore = e.attemptScore,
                            attemptCorrect = null, attemptWrong = null, attemptSkipped = null,
                            isHtml = e.isHtml, isArchiveSynced = syncedArchives.contains(e.id)
                        )
                        body.today.forEach { examEntities += mapExam(it, "TODAY") }
                        body.upcoming.forEach { examEntities += mapExam(it, "UPCOMING") }
                        body.archive.forEach { examEntities += mapExam(it, "ARCHIVE") }
                    }
                    delay(80L)
                }
            }
            if (subjectEntities.isNotEmpty()) dao.insertLiveExamSubjects(subjectEntities)
            if (examEntities.isNotEmpty()) dao.insertLiveExams(examEntities)
        }
    }

    private suspend fun storeLiveExamCatalog(body: LiveExamCatalogSyncResponse) {
        val syncedArchives = dao.getSyncedArchiveLiveExamIds().toSet()
        dao.insertLiveExamSubjects(body.subjects.map {
            LiveExamSubjectEntity(it.id, it.categoryId, it.name, it.slug, it.todayExamCount, it.isLocked, it.syllabus)
        })
        dao.insertLiveExams(body.exams.map {
            LiveExamEntity(
                id = it.id, subjectId = it.subjectId, topic = it.topic, slug = it.slug,
                description = it.description, marks = it.marks, passingMarks = it.passingMarks,
                negativeMarks = it.negativeMarks, duration = it.duration, liveAt = it.liveAt,
                bucket = it.bucket, questionsCount = it.questionsCount, isLocked = it.isLocked,
                hasAttempted = it.hasAttempted, attemptScore = it.attemptScore,
                attemptCorrect = it.attemptCorrect, attemptWrong = it.attemptWrong,
                attemptSkipped = it.attemptSkipped, isHtml = it.isHtml,
                isArchiveSynced = syncedArchives.contains(it.id)
            )
        })
    }

    private suspend fun syncSingleArchiveExamInternal(examId: Int) {
        runCatching {
            val resp = api.syncLiveExamArchive(examId)
            if (resp.isSuccessful && resp.body()?.ok == true) {
                val body = resp.body()!!
                val localFavs = dao.getFavouriteLiveExamQuestionIds().toSet()
                dao.insertLiveExamQuestions(body.questions.map { q ->
                    LiveExamQuestionEntity(
                        id = q.id,
                        liveExamId = examId,
                        subjectId = body.subjectId,
                        question = q.question,
                        answer1 = q.answer1,
                        answer2 = q.answer2,
                        answer3 = q.answer3,
                        answer4 = q.answer4,
                        correctAnswer = q.correctAnswer,
                        explanation = q.explanation,
                        title = q.title,
                        html = q.html,
                        userAnswer = body.userAnswers[q.id.toString()],
                        isFavourite = localFavs.contains(q.id)
                    )
                })
                dao.clearLiveExamMeritRows(examId)
                dao.insertLiveExamMeritRows(body.meritList.map { m ->
                    LiveExamMeritEntity(
                        rowKey = "${examId}_${m.rank}",
                        liveExamId = examId,
                        rank = m.rank,
                        userId = m.userId,
                        name = m.name,
                        score = m.score,
                        correctAnswers = m.correctAnswers,
                        wrongAnswers = m.wrongAnswers,
                        timeTaken = m.timeTaken,
                        isMe = m.isMe
                    )
                })
                dao.markLiveExamArchiveSynced(examId)
            }
        }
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

    // --- Real Auth (100% Live t20mcq.com users table) ---
    suspend fun login(identifier: String, password: String): ApiResult<UserDto> = safeCall {
        val body = parseBodyOrError(api.login(LoginRequest(identifier.trim(), password)))
        val token = body.token ?: return@safeCall ApiResult.Error("Missing token from server.")
        val user = body.user ?: return@safeCall ApiResult.Error("Missing user profile.")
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
        val token = body.token ?: return@safeCall ApiResult.Error("Google sign-in session could not be verified.")
        val user = body.user ?: return@safeCall ApiResult.Error("User profile missing.")
        sessionStore.saveSession(token, user)
        ApiResult.Success(user)
    }

    suspend fun logout() {
        runCatching { api.logout() }
        sessionStore.clearSession()
    }

    // --- Real Live Endpoints (Zero Dummy Data) ---
    suspend fun fetchHome(): HomeResponse? {
        val res = runCatching { api.home() }.getOrNull()
        if (res != null && res.isSuccessful && res.body()?.ok == true) {
            val body = res.body()!!
            body.user?.let { sessionStore.updateUser(it) }
            sessionStore.saveHomeCache(body)
            return body
        }
        return null
    }

    suspend fun fetchCourses(): ApiResult<List<CourseDto>> = safeCall {
        ApiResult.Success(parseBodyOrError(api.courses()).data)
    }

    suspend fun fetchVideos(): ApiResult<List<VideoDto>> = safeCall {
        ApiResult.Success(parseBodyOrError(api.videos()).data)
    }

    suspend fun fetchLiveExamCategories(): ApiResult<List<LiveExamCategoryDto>> = safeCall {
        ApiResult.Success(parseBodyOrError(api.liveExamCategories()).data)
    }

    suspend fun fetchLiveExamSubjects(catId: Int): ApiResult<List<LiveExamSubjectDto>> = safeCall {
        ApiResult.Success(parseBodyOrError(api.liveExamSubjects(catId)).data)
    }

    suspend fun fetchLiveExamsList(subjectId: Int): ApiResult<LiveExamListResponse> = safeCall {
        ApiResult.Success(parseBodyOrError(api.liveExamsList(subjectId)))
    }

    suspend fun startLiveExam(slug: String): ApiResult<StartLiveExamResponse> = safeCall {
        ApiResult.Success(parseBodyOrError(api.startLiveExam(slug)))
    }

    suspend fun submitLiveExam(liveExamId: Int, answers: Map<Int, String>, timeTaken: Int): ApiResult<SubmitLiveExamResponse> = safeCall {
        ApiResult.Success(parseBodyOrError(api.submitLiveExam(SubmitLiveExamRequest(liveExamId, answers.mapKeys { it.key.toString() }, timeTaken))))
    }

    suspend fun fetchLiveExamMeritList(slug: String): ApiResult<LiveExamMeritResponse> = safeCall {
        ApiResult.Success(parseBodyOrError(api.liveExamMeritList(slug)))
    }

    // --- Offline Local Actions (Zero Internet Needed) ---
    suspend fun searchOffline(query: String): List<McqQuestionEntity> = dao.searchMcqsOffline(query)

    suspend fun toggleBookmark(questionId: Int, current: Boolean) = dao.setMcqBookmarked(questionId, !current)

    suspend fun recordPracticeAnswer(
        prefix: String, questionId: Int, question: String?,
        a1: String?, a2: String?, a3: String?, a4: String?,
        correctAnswer: String?, selectedAnswer: String, explanation: String?
    ) {
        val status = if (correctAnswer?.trim() == selectedAnswer.trim()) "CORRECT" else "INCORRECT"
        dao.upsertRevisionAnswer(
            RevisionAnswerEntity(
                questionKey = "${prefix}_$questionId", status = status,
                question = HtmlHelper.toPlainText(question),
                answer1 = a1, answer2 = a2, answer3 = a3, answer4 = a4,
                correctAnswer = correctAnswer, selectedAnswer = selectedAnswer, explanation = explanation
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
        type: String, refId: Int, title: String,
        questions: List<QuestionDto>, selectedAnswers: Map<Int, String>,
        negativeMarksPct: Int, timeTakenSeconds: Int
    ): LocalGradeResult {
        val result = ExamGrader.grade(questions.associate { it.id to it.correctAnswer }, selectedAnswers, negativeMarksPct)
        dao.insertOfflineAttempt(
            OfflineAttemptEntity(
                type = type, refId = refId, title = title,
                totalQuestions = result.totalQuestions, correctAnswers = result.correct,
                wrongAnswers = result.wrong, skippedQuestions = result.skipped,
                negativeMarksPct = negativeMarksPct, score = result.score,
                percentage = result.percentage, timeTakenSeconds = timeTakenSeconds
            )
        )
        val revRows = questions.map { q ->
            val picked = selectedAnswers[q.id]
            val st = when {
                picked == null -> "SKIPPED"
                q.correctAnswer?.trim() == picked.trim() -> "CORRECT"
                else -> "INCORRECT"
            }
            RevisionAnswerEntity(
                questionKey = "${type}_${q.id}", status = st,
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
            ApiResult.Error("Cannot reach t20mcq.com/mobile-api. Make sure mobile-api is uploaded to cPanel.")
        }
    }

    private fun <T> parseBodyOrError(response: Response<T>): T {
        if (response.isSuccessful && response.body() != null) return response.body()!!
        val rawErr = runCatching { response.errorBody()?.string() }.getOrNull()
        val parsedMsg = rawErr?.let { runCatching { gson.fromJson(it, BasicResponse::class.java)?.message }.getOrNull() }
        throw ApiHttpException(parsedMsg?.takeIf { it.isNotBlank() } ?: "Server returned HTTP ${response.code()}", response.code())
    }

    private class ApiHttpException(message: String, val code: Int) : Exception(message)
}
