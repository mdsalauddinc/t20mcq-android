package com.t20mcq.app.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey val id: Int,
    val name: String,
    val slug: String,
    val image: String?,
    val description: String?,
    val mcq: Boolean,
    val modelTest: Boolean,
    val liveExam: Boolean,
    val questionBank: Boolean,
    val video: Boolean,
    val notes: Boolean,
    val parentId: Int?
)

@Entity(tableName = "subjects")
data class SubjectEntity(
    @PrimaryKey val id: Int,
    val name: String,
    val slug: String,
    val image: String?,
    val description: String?,
    val mcq: Boolean,
    val modelTest: Boolean,
    val liveExam: Boolean,
    val questionBank: Boolean,
    val video: Boolean,
    val notes: Boolean,
    val parentId: Int?
)

@Entity(
    tableName = "category_subject",
    primaryKeys = ["categoryId", "subjectId"],
    indices = [Index("subjectId")]
)
data class CategorySubjectEntity(
    val categoryId: Int,
    val subjectId: Int
)

@Entity(tableName = "chapters", indices = [Index("subjectId")])
data class ChapterEntity(
    @PrimaryKey val id: Int,
    val subjectId: Int,
    val name: String,
    val slug: String,
    val description: String?,
    val mcq: Boolean,
    val notes: Boolean,
    val mcqCount: Int,
    val notesCount: Int,
    val isLocked: Boolean,
    val isSynced: Boolean = false
)

@Entity(tableName = "mcq_questions", indices = [Index("chapterId"), Index("isBookmarked")])
data class McqQuestionEntity(
    @PrimaryKey val id: Int,
    val chapterId: Int,
    val question: String?,
    val answer1: String?,
    val answer2: String?,
    val answer3: String?,
    val answer4: String?,
    val correctAnswer: String?,
    val explanation: String?,
    val title: String?,
    val html: String?,
    val isBookmarked: Boolean = false
)

@Entity(tableName = "notes", indices = [Index("chapterId")])
data class NoteEntity(
    @PrimaryKey val id: Int,
    val chapterId: Int,
    val title: String,
    val html: String?,
    val updatedAt: String?
)

@Entity(tableName = "model_tests", indices = [Index("categoryId")])
data class ModelTestEntity(
    @PrimaryKey val id: Int,
    val categoryId: Int,
    val name: String,
    val slug: String,
    val description: String?,
    val marks: Int,
    val duration: Int,
    val questionCount: Int,
    val isLocked: Boolean,
    val isSynced: Boolean = false
)

@Entity(tableName = "model_test_questions", indices = [Index("modelTestId")])
data class ModelTestQuestionEntity(
    @PrimaryKey val id: Int,
    val modelTestId: Int,
    val question: String?,
    val answer1: String?,
    val answer2: String?,
    val answer3: String?,
    val answer4: String?,
    val correctAnswer: String?,
    val explanation: String?,
    val title: String?,
    val html: String?
)

@Entity(tableName = "question_banks", indices = [Index("categoryId")])
data class QuestionBankEntity(
    @PrimaryKey val id: Int,
    val categoryId: Int,
    val name: String,
    val slug: String,
    val description: String?,
    val questionCount: Int,
    val isLocked: Boolean,
    val isSynced: Boolean = false
)

@Entity(tableName = "question_bank_questions", indices = [Index("questionBankId")])
data class QuestionBankQuestionEntity(
    @PrimaryKey val id: Int,
    val questionBankId: Int,
    val question: String?,
    val answer1: String?,
    val answer2: String?,
    val answer3: String?,
    val answer4: String?,
    val correctAnswer: String?,
    val explanation: String?,
    val title: String?,
    val html: String?
)

@Entity(tableName = "blogs")
data class BlogEntity(
    @PrimaryKey val id: Int,
    val title: String,
    val slug: String,
    val body: String?,
    val image: String?,
    val createdAt: String?
)

@Entity(tableName = "correction_posts")
data class CorrectionPostEntity(
    @PrimaryKey val id: Int,
    val title: String,
    val body: String?,
    val examTopic: String?,
    val createdAt: String?
)

@Entity(tableName = "revision_answers", indices = [Index("status")])
data class RevisionAnswerEntity(
    @PrimaryKey val questionKey: String, // e.g. "MCQ_101", "MT_201", "QB_301"
    val status: String, // "CORRECT", "INCORRECT", "SKIPPED"
    val question: String,
    val answer1: String?,
    val answer2: String?,
    val answer3: String?,
    val answer4: String?,
    val correctAnswer: String?,
    val selectedAnswer: String?,
    val explanation: String?,
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "offline_attempts")
data class OfflineAttemptEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: String, // "MODEL_TEST", "SELF_TEST", or "ARCHIVE_RETAKE"
    val refId: Int,
    val title: String,
    val totalQuestions: Int,
    val correctAnswers: Int,
    val wrongAnswers: Int,
    val skippedQuestions: Int,
    val negativeMarksPct: Int,
    val score: Double,
    val percentage: Double,
    val timeTakenSeconds: Int,
    val createdAtMillis: Long = System.currentTimeMillis()
)

// --- Live MCQ Offline Cache Entities (Routine, Archive, Result, Merit List, Retake, Fav, Syllabus) ---
@Entity(tableName = "live_exam_subjects")
data class LiveExamSubjectEntity(
    @PrimaryKey val id: Int,
    val categoryId: Int,
    val name: String,
    val slug: String,
    val todayExamCount: Int,
    val isLocked: Boolean,
    val syllabus: String?
)

@Entity(tableName = "live_exams", indices = [Index("subjectId"), Index("bucket")])
data class LiveExamEntity(
    @PrimaryKey val id: Int,
    val subjectId: Int,
    val topic: String,
    val slug: String,
    val description: String?,
    val marks: Int,
    val passingMarks: Int,
    val negativeMarks: Int,
    val duration: Int,
    val liveAt: String,
    val bucket: String, // "TODAY", "UPCOMING", "ARCHIVE"
    val questionsCount: Int,
    val isLocked: Boolean,
    val hasAttempted: Boolean,
    val attemptScore: Double?,
    val attemptCorrect: Int?,
    val attemptWrong: Int?,
    val attemptSkipped: Int?,
    val isHtml: Boolean,
    val isArchiveSynced: Boolean = false
)

@Entity(tableName = "live_exam_questions", indices = [Index("liveExamId"), Index("subjectId"), Index("isFavourite")])
data class LiveExamQuestionEntity(
    @PrimaryKey val id: Int,
    val liveExamId: Int,
    val subjectId: Int,
    val question: String?,
    val answer1: String?,
    val answer2: String?,
    val answer3: String?,
    val answer4: String?,
    val correctAnswer: String?,
    val explanation: String?,
    val title: String?,
    val html: String?,
    val userAnswer: String?,
    val isFavourite: Boolean = false
)

@Entity(tableName = "live_exam_merit_rows", indices = [Index("liveExamId")])
data class LiveExamMeritEntity(
    @PrimaryKey val rowKey: String, // "${liveExamId}_${rank}"
    val liveExamId: Int,
    val rank: Int,
    val userId: Int,
    val name: String,
    val score: Double,
    val correctAnswers: Int,
    val wrongAnswers: Int,
    val timeTaken: Int?,
    val isMe: Boolean
)
