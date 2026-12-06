package com.t20mcq.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.t20mcq.app.data.local.entity.*
import kotlinx.coroutines.flow.Flow

@Dao
interface T20Dao {
    // --- Clear all content tables when switching Demo -> Live ---
    @Query("DELETE FROM categories") suspend fun clearCategories()
    @Query("DELETE FROM subjects") suspend fun clearSubjects()
    @Query("DELETE FROM category_subject") suspend fun clearCategorySubjects()
    @Query("DELETE FROM chapters") suspend fun clearChapters()
    @Query("DELETE FROM mcq_questions") suspend fun clearMcqQuestions()
    @Query("DELETE FROM notes") suspend fun clearNotes()
    @Query("DELETE FROM model_tests") suspend fun clearModelTests()
    @Query("DELETE FROM model_test_questions") suspend fun clearModelTestQuestions()
    @Query("DELETE FROM question_banks") suspend fun clearQuestionBanks()
    @Query("DELETE FROM question_bank_questions") suspend fun clearQuestionBankQuestions()
    @Query("DELETE FROM blogs") suspend fun clearBlogs()
    @Query("DELETE FROM correction_posts") suspend fun clearCorrectionPosts()

    @Query("SELECT COUNT(*) FROM categories")
    suspend fun getCategoryCount(): Int

    // --- Categories ---
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCategories(items: List<CategoryEntity>)

    @Query("SELECT * FROM categories WHERE mcq = 1 ORDER BY id ASC")
    fun observeMcqCategories(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories WHERE notes = 1 ORDER BY id ASC")
    fun observeNotesCategories(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories WHERE modelTest = 1 OR id IN (SELECT DISTINCT categoryId FROM model_tests) ORDER BY id ASC")
    fun observeModelTestCategories(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories WHERE questionBank = 1 OR id IN (SELECT DISTINCT categoryId FROM question_banks) ORDER BY id ASC")
    fun observeQuestionBankCategories(): Flow<List<CategoryEntity>>

    // --- Subjects & Pivot ---
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSubjects(items: List<SubjectEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCategorySubjects(items: List<CategorySubjectEntity>)

    @Query("""
        SELECT s.* FROM subjects s
        INNER JOIN category_subject cs ON cs.subjectId = s.id
        WHERE cs.categoryId = :categoryId AND s.mcq = 1
        ORDER BY s.id ASC
    """)
    fun observeMcqSubjects(categoryId: Int): Flow<List<SubjectEntity>>

    @Query("""
        SELECT s.* FROM subjects s
        INNER JOIN category_subject cs ON cs.subjectId = s.id
        WHERE cs.categoryId = :categoryId AND s.notes = 1
        ORDER BY s.id ASC
    """)
    fun observeNotesSubjects(categoryId: Int): Flow<List<SubjectEntity>>

    // --- Chapters ---
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChapters(items: List<ChapterEntity>)

    @Query("SELECT id FROM chapters WHERE isSynced = 1")
    suspend fun getSyncedChapterIds(): List<Int>

    @Query("SELECT id FROM chapters WHERE isLocked = 0 AND isSynced = 0 ORDER BY id ASC")
    suspend fun getPendingUnlockedChapterIds(): List<Int>

    @Query("UPDATE chapters SET isSynced = 1 WHERE id IN (:ids)")
    suspend fun markChaptersSynced(ids: List<Int>)

    @Query("SELECT * FROM chapters WHERE subjectId = :subjectId AND mcq = 1 ORDER BY id ASC")
    fun observeMcqChapters(subjectId: Int): Flow<List<ChapterEntity>>

    @Query("SELECT * FROM chapters WHERE subjectId = :subjectId AND notes = 1 ORDER BY id ASC")
    fun observeNotesChapters(subjectId: Int): Flow<List<ChapterEntity>>

    @Query("SELECT * FROM chapters WHERE isSynced = 1 AND isLocked = 0 ORDER BY subjectId ASC, id ASC")
    fun observeReadyChapters(): Flow<List<ChapterEntity>>

    // --- MCQ Questions ---
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMcqQuestions(items: List<McqQuestionEntity>)

    @Query("SELECT id FROM mcq_questions WHERE isBookmarked = 1")
    suspend fun getBookmarkedMcqIds(): List<Int>

    @Query("SELECT * FROM mcq_questions WHERE chapterId = :chapterId ORDER BY id ASC")
    fun observeMcqQuestions(chapterId: Int): Flow<List<McqQuestionEntity>>

    @Query("SELECT * FROM mcq_questions WHERE chapterId IN (:chapterIds) ORDER BY RANDOM() LIMIT :limit")
    suspend fun getRandomMcqsByChapters(chapterIds: List<Int>, limit: Int): List<McqQuestionEntity>

    @Query("SELECT * FROM mcq_questions WHERE question LIKE '%' || :query || '%' OR explanation LIKE '%' || :query || '%' LIMIT 50")
    suspend fun searchMcqsOffline(query: String): List<McqQuestionEntity>

    @Query("SELECT * FROM mcq_questions WHERE isBookmarked = 1 ORDER BY id DESC")
    fun observeBookmarkedMcqs(): Flow<List<McqQuestionEntity>>

    @Query("UPDATE mcq_questions SET isBookmarked = :bookmarked WHERE id = :questionId")
    suspend fun setMcqBookmarked(questionId: Int, bookmarked: Boolean)

    @Query("SELECT COUNT(*) FROM mcq_questions")
    fun observeOfflineMcqCount(): Flow<Int>

    // --- Notes ---
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNotes(items: List<NoteEntity>)

    @Query("SELECT * FROM notes WHERE chapterId = :chapterId ORDER BY id ASC")
    fun observeNotesByChapter(chapterId: Int): Flow<List<NoteEntity>>

    @Query("SELECT COUNT(*) FROM notes")
    fun observeOfflineNotesCount(): Flow<Int>

    // --- Model Tests ---
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertModelTests(items: List<ModelTestEntity>)

    @Query("SELECT id FROM model_tests WHERE isSynced = 1")
    suspend fun getSyncedModelTestIds(): List<Int>

    @Query("SELECT id FROM model_tests WHERE isLocked = 0 AND isSynced = 0 ORDER BY id ASC")
    suspend fun getPendingUnlockedModelTestIds(): List<Int>

    @Query("UPDATE model_tests SET isSynced = 1 WHERE id = :id")
    suspend fun markModelTestSynced(id: Int)

    @Query("SELECT * FROM model_tests WHERE categoryId = :categoryId ORDER BY id ASC")
    fun observeModelTests(categoryId: Int): Flow<List<ModelTestEntity>>

    @Query("SELECT * FROM model_tests WHERE id = :id LIMIT 1")
    suspend fun getModelTestById(id: Int): ModelTestEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertModelTestQuestions(items: List<ModelTestQuestionEntity>)

    @Query("SELECT * FROM model_test_questions WHERE modelTestId = :modelTestId ORDER BY id ASC")
    suspend fun getModelTestQuestions(modelTestId: Int): List<ModelTestQuestionEntity>

    // --- Question Banks ---
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertQuestionBanks(items: List<QuestionBankEntity>)

    @Query("SELECT id FROM question_banks WHERE isSynced = 1")
    suspend fun getSyncedQuestionBankIds(): List<Int>

    @Query("SELECT id FROM question_banks WHERE isLocked = 0 AND isSynced = 0 ORDER BY id ASC")
    suspend fun getPendingUnlockedQuestionBankIds(): List<Int>

    @Query("UPDATE question_banks SET isSynced = 1 WHERE id = :id")
    suspend fun markQuestionBankSynced(id: Int)

    @Query("SELECT * FROM question_banks WHERE categoryId = :categoryId ORDER BY id ASC")
    fun observeQuestionBanks(categoryId: Int): Flow<List<QuestionBankEntity>>

    @Query("SELECT * FROM question_banks WHERE isSynced = 1 AND isLocked = 0 ORDER BY categoryId ASC, id ASC")
    fun observeReadyQuestionBanks(): Flow<List<QuestionBankEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertQuestionBankQuestions(items: List<QuestionBankQuestionEntity>)

    @Query("SELECT * FROM question_bank_questions WHERE questionBankId = :qbId ORDER BY id ASC")
    fun observeQuestionBankQuestions(qbId: Int): Flow<List<QuestionBankQuestionEntity>>

    @Query("SELECT * FROM question_bank_questions WHERE questionBankId IN (:qbIds) ORDER BY RANDOM() LIMIT :limit")
    suspend fun getRandomQbQuestions(qbIds: List<Int>, limit: Int): List<QuestionBankQuestionEntity>

    @Query("SELECT COUNT(*) FROM question_bank_questions")
    fun observeOfflineQbQuestionCount(): Flow<Int>

    // --- Blogs & Correction Posts ---
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBlogs(items: List<BlogEntity>)

    @Query("SELECT * FROM blogs ORDER BY id DESC")
    fun observeBlogs(): Flow<List<BlogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCorrectionPosts(items: List<CorrectionPostEntity>)

    @Query("SELECT * FROM correction_posts ORDER BY id DESC")
    fun observeCorrectionPosts(): Flow<List<CorrectionPostEntity>>

    // --- Revision (Correct / Incorrect / Skipped) ---
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRevisionAnswer(item: RevisionAnswerEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRevisionAnswers(items: List<RevisionAnswerEntity>)

    @Query("SELECT * FROM revision_answers WHERE status = :status ORDER BY updatedAtMillis DESC")
    fun observeRevisionByStatus(status: String): Flow<List<RevisionAnswerEntity>>

    @Query("SELECT COUNT(*) FROM revision_answers WHERE status = :status")
    fun observeRevisionCount(status: String): Flow<Int>

    // --- Offline Exam Attempts ---
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOfflineAttempt(attempt: OfflineAttemptEntity): Long

    @Query("SELECT * FROM offline_attempts ORDER BY createdAtMillis DESC LIMIT 50")
    fun observeOfflineAttempts(): Flow<List<OfflineAttemptEntity>>

    // --- Live MCQ Offline Tables (Routine, Archive, Result, Merit List, Retake, Fav, Syllabus) ---
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLiveExamSubjects(items: List<LiveExamSubjectEntity>)

    @Query("SELECT * FROM live_exam_subjects ORDER BY id ASC")
    fun observeLiveExamSubjects(): Flow<List<LiveExamSubjectEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLiveExams(items: List<LiveExamEntity>)

    @Query("SELECT id FROM live_exams WHERE isArchiveSynced = 1")
    suspend fun getSyncedArchiveLiveExamIds(): List<Int>

    @Query("SELECT id FROM live_exams WHERE bucket = 'ARCHIVE' AND isLocked = 0 AND isArchiveSynced = 0 ORDER BY liveAt DESC LIMIT 30")
    suspend fun getPendingArchiveLiveExamIds(): List<Int>

    @Query("UPDATE live_exams SET isArchiveSynced = 1 WHERE id = :examId")
    suspend fun markLiveExamArchiveSynced(examId: Int)

    @Query("SELECT * FROM live_exams WHERE subjectId = :subjectId AND bucket = :bucket ORDER BY liveAt DESC, id DESC")
    fun observeLiveExamsByBucket(subjectId: Int, bucket: String): Flow<List<LiveExamEntity>>

    @Query("SELECT * FROM live_exams WHERE subjectId = :subjectId AND bucket = 'UPCOMING' ORDER BY liveAt ASC, id ASC")
    fun observeLiveExamRoutine(subjectId: Int): Flow<List<LiveExamEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLiveExamQuestions(items: List<LiveExamQuestionEntity>)

    @Query("SELECT id FROM live_exam_questions WHERE isFavourite = 1")
    suspend fun getFavouriteLiveExamQuestionIds(): List<Int>

    @Query("SELECT * FROM live_exam_questions WHERE liveExamId = :examId ORDER BY id ASC")
    fun observeLiveExamQuestions(examId: Int): Flow<List<LiveExamQuestionEntity>>

    @Query("SELECT * FROM live_exam_questions WHERE liveExamId = :examId ORDER BY id ASC")
    suspend fun getLiveExamQuestionsSync(examId: Int): List<LiveExamQuestionEntity>

    @Query("SELECT * FROM live_exam_questions WHERE subjectId = :subjectId AND isFavourite = 1 ORDER BY id DESC")
    fun observeFavouriteLiveExamQuestions(subjectId: Int): Flow<List<LiveExamQuestionEntity>>

    @Query("UPDATE live_exam_questions SET isFavourite = :fav WHERE id = :questionId")
    suspend fun setLiveExamQuestionFavourite(questionId: Int, fav: Boolean)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLiveExamMeritRows(items: List<LiveExamMeritEntity>)

    @Query("DELETE FROM live_exam_merit_rows WHERE liveExamId = :examId")
    suspend fun clearLiveExamMeritRows(examId: Int)

    @Query("SELECT * FROM live_exam_merit_rows WHERE liveExamId = :examId ORDER BY rank ASC")
    fun observeLiveExamMeritRows(examId: Int): Flow<List<LiveExamMeritEntity>>
}
