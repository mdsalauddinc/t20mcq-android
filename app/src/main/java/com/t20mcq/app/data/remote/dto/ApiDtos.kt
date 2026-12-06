package com.t20mcq.app.data.remote.dto

import com.google.gson.annotations.SerializedName

data class HealthResponse(
    val ok: Boolean = false,
    val service: String? = null,
    val version: String? = null
)

data class LoginRequest(
    val identifier: String,
    val password: String,
    @SerializedName("device_name") val deviceName: String = "Android App"
)

data class RegisterRequest(
    val name: String,
    val identifier: String,
    val password: String,
    @SerializedName("password_confirmation") val passwordConfirmation: String,
    val referral: String? = null,
    @SerializedName("device_name") val deviceName: String = "Android App"
)

data class GoogleSessionRequest(
    val cookies: String,
    @SerializedName("device_name") val deviceName: String = "Android Google Login"
)

data class AuthResponse(
    val ok: Boolean = false,
    val message: String? = null,
    val token: String? = null,
    val user: UserDto? = null
)

data class MeResponse(val ok: Boolean = false, val user: UserDto? = null)
data class BasicResponse(val ok: Boolean = false, val message: String? = null)

data class UserDto(
    val id: Int = 0,
    val name: String = "",
    val email: String = "",
    val avatar: String? = null,
    val role: String = "user",
    @SerializedName("referral_code") val referralCode: String? = null,
    @SerializedName("active_courses") val activeCourses: List<ActiveCourseDto> = emptyList(),
    @SerializedName("unlocked_category_ids") val unlockedCategoryIds: List<Int> = emptyList()
)

data class ActiveCourseDto(
    val id: Int = 0,
    val title: String = "",
    val subtitle: String? = null,
    val slug: String = "",
    val thumbnail: String? = null,
    @SerializedName("purchased_at") val purchasedAt: String? = null,
    @SerializedName("expires_at") val expiresAt: String? = null
)

data class HomeResponse(
    val ok: Boolean = false,
    val counts: PlatformCountsDto = PlatformCountsDto(),
    @SerializedName("today_live_exams") val todayLiveExams: List<LiveExamDto> = emptyList(),
    @SerializedName("top_scorers") val topScorers: TopScorersGroupDto = TopScorersGroupDto(),
    val user: UserDto? = null
)

data class PlatformCountsDto(
    val questions: Int = 0,
    val notes: Int = 0,
    @SerializedName("model_tests") val modelTests: Int = 0,
    @SerializedName("live_exams") val liveExams: Int = 0,
    @SerializedName("question_banks") val questionBanks: Int = 0
)

data class TopScorersGroupDto(
    val daily: List<ScorerDto> = emptyList(),
    val weekly: List<ScorerDto> = emptyList(),
    val monthly: List<ScorerDto> = emptyList()
)

data class TopScorersListResponse(
    val ok: Boolean = false,
    val period: String = "daily",
    val page: Int = 1,
    val data: List<ScorerDto> = emptyList()
)

data class ScorerDto(
    val rank: Int = 0,
    @SerializedName("user_id") val userId: Int = 0,
    val name: String = "",
    val avatar: String? = null,
    @SerializedName("total_score") val totalScore: Double = 0.0,
    @SerializedName("exams_attempted") val examsAttempted: Int = 0
)

data class SyncCatalogResponse(
    val ok: Boolean = false,
    @SerializedName("synced_at") val syncedAt: String = "",
    @SerializedName("unlocked_category_ids") val unlockedCategoryIds: List<Int> = emptyList(),
    val categories: List<CategoryDto> = emptyList(),
    val subjects: List<SubjectDto> = emptyList(),
    @SerializedName("category_subject") val categorySubject: List<CategorySubjectDto> = emptyList(),
    val chapters: List<ChapterDto> = emptyList(),
    @SerializedName("model_tests") val modelTests: List<ModelTestDto> = emptyList(),
    @SerializedName("question_banks") val questionBanks: List<QuestionBankDto> = emptyList()
)

data class CategoryDto(
    val id: Int, val name: String, val slug: String, val image: String?, val description: String?,
    val mcq: Boolean, @SerializedName("model_test") val modelTest: Boolean,
    @SerializedName("live_exam") val liveExam: Boolean, @SerializedName("question_bank") val questionBank: Boolean,
    val video: Boolean, val notes: Boolean, @SerializedName("parent_id") val parentId: Int?
)

data class SubjectDto(
    val id: Int, val name: String, val slug: String, val image: String?, val description: String?,
    val mcq: Boolean, @SerializedName("model_test") val modelTest: Boolean,
    @SerializedName("live_exam") val liveExam: Boolean, @SerializedName("question_bank") val questionBank: Boolean,
    val video: Boolean, val notes: Boolean, @SerializedName("parent_id") val parentId: Int?
)

data class CategorySubjectDto(
    @SerializedName("category_id") val categoryId: Int,
    @SerializedName("subject_id") val subjectId: Int
)

data class ChapterDto(
    val id: Int, @SerializedName("subject_id") val subjectId: Int, val name: String, val slug: String,
    val description: String?, val mcq: Boolean, val notes: Boolean,
    @SerializedName("mcq_count") val mcqCount: Int, @SerializedName("notes_count") val notesCount: Int,
    @SerializedName("is_locked") val isLocked: Boolean
)

data class ModelTestDto(
    val id: Int, @SerializedName("category_id") val categoryId: Int, val name: String, val slug: String,
    val description: String?, val marks: Int, val duration: Int,
    @SerializedName("question_count") val questionCount: Int, @SerializedName("is_locked") val isLocked: Boolean
)

data class QuestionBankDto(
    val id: Int, @SerializedName("category_id") val categoryId: Int, val name: String, val slug: String,
    val description: String?, @SerializedName("question_count") val questionCount: Int,
    @SerializedName("is_locked") val isLocked: Boolean
)

data class QuestionDto(
    val id: Int,
    @SerializedName("chapter_id") val chapterId: Int? = null,
    @SerializedName("model_test_id") val modelTestId: Int? = null,
    @SerializedName("question_bank_id") val questionBankId: Int? = null,
    val question: String? = null,
    val answer1: String? = null,
    val answer2: String? = null,
    val answer3: String? = null,
    val answer4: String? = null,
    @SerializedName("correct_answer") val correctAnswer: String? = null,
    val explanation: String? = null,
    val title: String? = null,
    val html: String? = null
)

data class NoteDto(
    val id: Int, @SerializedName("chapter_id") val chapterId: Int,
    val title: String, val html: String?, @SerializedName("updated_at") val updatedAt: String?
)

data class ChapterSyncResponse(
    val ok: Boolean = false, @SerializedName("chapter_id") val chapterId: Int = 0,
    val mcqs: List<QuestionDto> = emptyList(), val notes: List<NoteDto> = emptyList()
)

data class ModelTestSyncResponse(
    val ok: Boolean = false, @SerializedName("model_test_id") val modelTestId: Int = 0,
    val questions: List<QuestionDto> = emptyList()
)

data class QuestionBankSyncResponse(
    val ok: Boolean = false, @SerializedName("question_bank_id") val questionBankId: Int = 0,
    val questions: List<QuestionDto> = emptyList()
)

data class BlogDto(
    val id: Int, val title: String, val slug: String, val body: String?, val image: String?,
    @SerializedName("created_at") val createdAt: String?
)
data class BlogsResponse(val ok: Boolean = false, val data: List<BlogDto> = emptyList())

data class CorrectionPostDto(
    val id: Int, val title: String, val body: String?,
    @SerializedName("exam_topic") val examTopic: String?,
    @SerializedName("created_at") val createdAt: String?
)
data class CorrectionsResponse(val ok: Boolean = false, val data: List<CorrectionPostDto> = emptyList())

data class VideoDto(
    val id: Int, val title: String, val slug: String, val thumbnail: String?,
    @SerializedName("video_url") val videoUrl: String, val description: String?,
    @SerializedName("subject_id") val subjectId: Int, @SerializedName("subject_name") val subjectName: String?
)
data class VideosResponse(val ok: Boolean = false, val data: List<VideoDto> = emptyList())

data class CourseDto(
    val id: Int, val title: String, val subtitle: String?, val slug: String,
    val thumbnail: String?, @SerializedName("cover_image") val coverImage: String?,
    val feature1: String?, val feature2: String?, val feature3: String?,
    val classes: String?, val sheets: String?, val exams: String?,
    val price: Double, @SerializedName("sale_price") val salePrice: Double?, val validity: Int,
    @SerializedName("is_enrolled") val isEnrolled: Boolean,
    @SerializedName("purchase_url") val purchaseUrl: String
)
data class CoursesResponse(val ok: Boolean = false, val data: List<CourseDto> = emptyList())

data class LiveExamCategoryDto(
    val id: Int, val name: String, val slug: String,
    @SerializedName("parent_id") val parentId: Int?,
    @SerializedName("today_exam_count") val todayExamCount: Int
)
data class LiveExamCategoriesResponse(val ok: Boolean = false, val data: List<LiveExamCategoryDto> = emptyList())

data class LiveExamSubjectDto(
    val id: Int, val name: String, val slug: String,
    @SerializedName("today_exam_count") val todayExamCount: Int,
    @SerializedName("is_locked") val isLocked: Boolean
)
data class LiveExamSubjectsResponse(val ok: Boolean = false, val data: List<LiveExamSubjectDto> = emptyList())

data class LiveExamDto(
    val id: Int, val topic: String, val slug: String, val description: String? = null,
    val marks: Int = 0, @SerializedName("passing_marks") val passingMarks: Int = 0,
    @SerializedName("negative_marks") val negativeMarks: Int = 0, val duration: Int = 10,
    @SerializedName("live_at") val liveAt: String = "", @SerializedName("subject_id") val subjectId: Int = 0,
    @SerializedName("subject_name") val subjectName: String? = null,
    @SerializedName("questions_count") val questionsCount: Int = 0,
    @SerializedName("attendee_count") val attendeeCount: Int = 0,
    @SerializedName("is_locked") val isLocked: Boolean = false,
    @SerializedName("has_attempted") val hasAttempted: Boolean = false,
    @SerializedName("attempt_score") val attemptScore: Double? = null,
    @SerializedName("is_html") val isHtml: Boolean = false
)

data class LiveExamListResponse(
    val ok: Boolean = false, val syllabus: String? = null,
    val today: List<LiveExamDto> = emptyList(),
    val upcoming: List<LiveExamDto> = emptyList(),
    val archive: List<LiveExamDto> = emptyList()
)

data class StartLiveExamResponse(
    val ok: Boolean = false, val message: String? = null,
    @SerializedName("live_exam") val liveExam: LiveExamDto? = null,
    val questions: List<QuestionDto> = emptyList(), val html: String? = null, val elapsed: Int = 0
)

data class SubmitLiveExamRequest(
    @SerializedName("live_exam_id") val liveExamId: Int,
    val answers: Map<String, String>,
    @SerializedName("time_taken") val timeTaken: Int
)

data class SubmitLiveExamResponse(
    val ok: Boolean = false, val message: String = "",
    @SerializedName("attempt_id") val attemptId: Int = 0
)

data class LiveExamAttemptDto(
    val id: Int = 0, val score: Double = 0.0,
    @SerializedName("total_questions") val totalQuestions: Int = 0,
    @SerializedName("correct_answers") val correctAnswers: Int = 0,
    @SerializedName("wrong_answers") val wrongAnswers: Int = 0,
    @SerializedName("skipped_questions") val skippedQuestions: Int = 0,
    @SerializedName("time_taken") val timeTaken: Int? = null
)

data class LiveExamResultResponse(
    val ok: Boolean = false, val published: Boolean = false,
    @SerializedName("live_exam") val liveExam: LiveExamDto? = null,
    val attempt: LiveExamAttemptDto? = null,
    val questions: List<QuestionDto> = emptyList(),
    @SerializedName("user_answers") val userAnswers: Map<String, String> = emptyMap()
)

data class LiveExamMeritRowDto(
    val rank: Int, @SerializedName("user_id") val userId: Int, val name: String,
    val score: Double, @SerializedName("correct_answers") val correctAnswers: Int,
    @SerializedName("wrong_answers") val wrongAnswers: Int, @SerializedName("time_taken") val timeTaken: Int?
)

data class LiveExamMeritResponse(
    val ok: Boolean = false, val published: Boolean = false,
    @SerializedName("merit_list") val meritList: List<LiveExamMeritRowDto> = emptyList(),
    @SerializedName("my_rank") val myRank: Int? = null
)

data class DashboardPerformanceDto(
    @SerializedName("total_exams") val totalExams: Int = 0,
    @SerializedName("average_score") val averageScore: Double = 0.0,
    @SerializedName("highest_score") val highestScore: Double = 0.0,
    @SerializedName("favourites_count") val favouritesCount: Int = 0
)

data class RecentLiveAttemptDto(
    val id: Int, @SerializedName("live_exam_id") val liveExamId: Int,
    val topic: String, val slug: String, @SerializedName("live_at") val liveAt: String,
    @SerializedName("subject_name") val subjectName: String, val score: Double,
    @SerializedName("total_questions") val totalQuestions: Int,
    @SerializedName("correct_answers") val correctAnswers: Int,
    @SerializedName("wrong_answers") val wrongAnswers: Int,
    @SerializedName("skipped_questions") val skippedQuestions: Int,
    @SerializedName("time_taken") val timeTaken: Int?
)

data class UserDashboardResponse(
    val ok: Boolean = false, val user: UserDto? = null,
    val performance: DashboardPerformanceDto = DashboardPerformanceDto(),
    @SerializedName("recent_exams") val recentExams: List<RecentLiveAttemptDto> = emptyList()
)

// --- Live MCQ Offline Sync DTOs ---
data class LiveExamSubjectSyncDto(
    val id: Int,
    @SerializedName("category_id") val categoryId: Int,
    val name: String,
    val slug: String,
    @SerializedName("today_exam_count") val todayExamCount: Int,
    @SerializedName("is_locked") val isLocked: Boolean,
    val syllabus: String?
)

data class LiveExamSyncItemDto(
    val id: Int,
    @SerializedName("subject_id") val subjectId: Int,
    val topic: String,
    val slug: String,
    val description: String?,
    val marks: Int,
    @SerializedName("passing_marks") val passingMarks: Int,
    @SerializedName("negative_marks") val negativeMarks: Int,
    val duration: Int,
    @SerializedName("live_at") val liveAt: String,
    val bucket: String,
    @SerializedName("questions_count") val questionsCount: Int,
    @SerializedName("is_locked") val isLocked: Boolean,
    @SerializedName("has_attempted") val hasAttempted: Boolean,
    @SerializedName("attempt_score") val attemptScore: Double?,
    @SerializedName("attempt_correct") val attemptCorrect: Int?,
    @SerializedName("attempt_wrong") val attemptWrong: Int?,
    @SerializedName("attempt_skipped") val attemptSkipped: Int?,
    @SerializedName("is_html") val isHtml: Boolean
)

data class LiveExamCatalogSyncResponse(
    val ok: Boolean = false,
    val today: String = "",
    val subjects: List<LiveExamSubjectSyncDto> = emptyList(),
    val exams: List<LiveExamSyncItemDto> = emptyList(),
    @SerializedName("favourite_question_ids") val favouriteQuestionIds: List<Int> = emptyList()
)

data class LiveExamArchiveMeritDto(
    val rank: Int,
    @SerializedName("user_id") val userId: Int,
    val name: String,
    val score: Double,
    @SerializedName("correct_answers") val correctAnswers: Int,
    @SerializedName("wrong_answers") val wrongAnswers: Int,
    @SerializedName("time_taken") val timeTaken: Int?,
    @SerializedName("is_me") val isMe: Boolean = false
)

data class LiveExamArchiveSyncResponse(
    val ok: Boolean = false,
    @SerializedName("live_exam_id") val liveExamId: Int = 0,
    @SerializedName("subject_id") val subjectId: Int = 0,
    val questions: List<QuestionDto> = emptyList(),
    @SerializedName("user_answers") val userAnswers: Map<String, String> = emptyMap(),
    @SerializedName("merit_list") val meritList: List<LiveExamArchiveMeritDto> = emptyList()
)
