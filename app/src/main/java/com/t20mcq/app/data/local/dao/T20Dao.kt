package com.t20mcq.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.t20mcq.app.data.local.entity.BlogEntity
import com.t20mcq.app.data.local.entity.CategoryEntity
import com.t20mcq.app.data.local.entity.CategorySubjectEntity
import com.t20mcq.app.data.local.entity.ChapterEntity
import com.t20mcq.app.data.local.entity.McqQuestionEntity
import com.t20mcq.app.data.local.entity.ModelTestEntity
import com.t20mcq.app.data.local.entity.ModelTestQuestionEntity
import com.t20mcq.app.data.local.entity.NoteEntity
import com.t20mcq.app.data.local.entity.OfflineAttemptEntity
import com.t20mcq.app.data.local.entity.QuestionBankEntity
import com.t20mcq.app.data.local.entity.QuestionBankQuestionEntity
import com.t20mcq.app.data.local.entity.SubjectEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface T20Dao {
    // --- Categories ---
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCategories(items: List<CategoryEntity>)

    @Query("SELECT * FROM categories WHERE mcq = 1 ORDER BY id ASC")
    fun observeMcqCategories(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories WHERE notes = 1 ORDER BY id ASC")
    fun observeNotesCategories(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories WHERE modelTest = 1 ORDER BY id ASC")
    fun observeModelTestCategories(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories WHERE questionBank = 1 ORDER BY id ASC")
    fun observeQuestionBankCategories(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories ORDER BY id ASC")
    suspend fun getAllCategories(): List<CategoryEntity>

    // --- Subjects & Pivot ---
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSubjects(items: List<SubjectEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCategorySubjects(items: List<CategorySubjectEntity>)

    @Query("DELETE FROM category_subject")
    suspend fun clearCategorySubjects()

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

    @Query("SELECT * FROM subjects ORDER BY id ASC")
    suspend fun getAllSubjects(): List<SubjectEntity>

    // --- Chapters ---
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChapters(items: List<ChapterEntity>)

    @Query("SELECT id FROM chapters WHERE isDownloaded = 1")
    suspend fun getDownloadedChapterIds(): List<Int>

    @Query("UPDATE chapters SET isDownloaded = 1 WHERE id IN (:ids)")
    suspend fun markChaptersDownloaded(ids: List<Int>)

    @Query("SELECT * FROM chapters WHERE subjectId = :subjectId AND mcq = 1 ORDER BY id ASC")
    fun observeMcqChapters(subjectId: Int): Flow<List<ChapterEntity>>

    @Query("SELECT * FROM chapters WHERE subjectId = :subjectId AND notes = 1 ORDER BY id ASC")
    fun observeNotesChapters(subjectId: Int): Flow<List<ChapterEntity>>

    @Query("SELECT * FROM chapters WHERE isDownloaded = 1 AND isLocked = 0 ORDER BY subjectId ASC, id ASC")
    fun observeDownloadedChapters(): Flow<List<ChapterEntity>>

    @Query("SELECT * FROM chapters WHERE id = :chapterId LIMIT 1")
    suspend fun getChapterById(chapterId: Int): ChapterEntity?

    // --- MCQ Questions ---
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMcqQuestions(items: List<McqQuestionEntity>)

    @Query("SELECT id FROM mcq_questions WHERE isBookmarked = 1")
    suspend fun getBookmarkedMcqIds(): List<Int>

    @Query("SELECT * FROM mcq_questions WHERE chapterId = :chapterId ORDER BY id ASC")
    fun observeMcqQuestions(chapterId: Int): Flow<List<McqQuestionEntity>>

    @Query("SELECT * FROM mcq_questions WHERE chapterId IN (:chapterIds) ORDER BY RANDOM() LIMIT :limit")
    suspend fun getRandomMcqsByChapters(chapterIds: List<Int>, limit: Int): List<McqQuestionEntity>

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

    @Query("SELECT id FROM model_tests WHERE isDownloaded = 1")
    suspend fun getDownloadedModelTestIds(): List<Int>

    @Query("UPDATE model_tests SET isDownloaded = 1 WHERE id = :id")
    suspend fun markModelTestDownloaded(id: Int)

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

    @Query("SELECT id FROM question_banks WHERE isDownloaded = 1")
    suspend fun getDownloadedQuestionBankIds(): List<Int>

    @Query("UPDATE question_banks SET isDownloaded = 1 WHERE id = :id")
    suspend fun markQuestionBankDownloaded(id: Int)

    @Query("SELECT * FROM question_banks WHERE categoryId = :categoryId ORDER BY id ASC")
    fun observeQuestionBanks(categoryId: Int): Flow<List<QuestionBankEntity>>

    @Query("SELECT * FROM question_banks WHERE isDownloaded = 1 AND isLocked = 0 ORDER BY categoryId ASC, id ASC")
    fun observeDownloadedQuestionBanks(): Flow<List<QuestionBankEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertQuestionBankQuestions(items: List<QuestionBankQuestionEntity>)

    @Query("SELECT * FROM question_bank_questions WHERE questionBankId = :qbId ORDER BY id ASC")
    fun observeQuestionBankQuestions(qbId: Int): Flow<List<QuestionBankQuestionEntity>>

    @Query("SELECT * FROM question_bank_questions WHERE questionBankId IN (:qbIds) ORDER BY RANDOM() LIMIT :limit")
    suspend fun getRandomQbQuestions(qbIds: List<Int>, limit: Int): List<QuestionBankQuestionEntity>

    @Query("SELECT COUNT(*) FROM question_bank_questions")
    fun observeOfflineQbQuestionCount(): Flow<Int>

    // --- Blogs ---
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBlogs(items: List<BlogEntity>)

    @Query("SELECT * FROM blogs ORDER BY id DESC")
    fun observeBlogs(): Flow<List<BlogEntity>>

    // --- Offline Exam Attempts ---
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOfflineAttempt(attempt: OfflineAttemptEntity): Long

    @Query("SELECT * FROM offline_attempts ORDER BY createdAtMillis DESC LIMIT 50")
    fun observeOfflineAttempts(): Flow<List<OfflineAttemptEntity>>
}
