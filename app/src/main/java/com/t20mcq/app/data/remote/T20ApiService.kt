package com.t20mcq.app.data.remote

import com.t20mcq.app.data.remote.dto.*
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

interface T20ApiService {
    @GET("health")
    suspend fun health(): Response<HealthResponse>

    @POST("auth/login")
    suspend fun login(@Body body: LoginRequest): Response<AuthResponse>

    @POST("auth/register")
    suspend fun register(@Body body: RegisterRequest): Response<AuthResponse>

    @POST("auth/google-session")
    suspend fun exchangeGoogleSession(@Body body: GoogleSessionRequest): Response<AuthResponse>

    @POST("auth/logout")
    suspend fun logout(): Response<BasicResponse>

    @GET("auth/me")
    suspend fun me(): Response<MeResponse>

    @GET("home")
    suspend fun home(): Response<HomeResponse>

    @GET("top-scorers")
    suspend fun topScorers(@Query("period") period: String = "daily"): Response<TopScorersListResponse>

    @GET("sync/catalog")
    suspend fun syncCatalog(): Response<SyncCatalogResponse>

    @GET("sync/chapter/{chapterId}")
    suspend fun syncChapter(@Path("chapterId") chapterId: Int): Response<ChapterSyncResponse>

    @GET("sync/model-test/{modelTestId}")
    suspend fun syncModelTest(@Path("modelTestId") modelTestId: Int): Response<ModelTestSyncResponse>

    @GET("sync/question-bank/{questionBankId}")
    suspend fun syncQuestionBank(@Path("questionBankId") questionBankId: Int): Response<QuestionBankSyncResponse>

    @GET("sync/blogs")
    suspend fun syncBlogs(): Response<BlogsResponse>

    @GET("sync/live-exams-catalog")
    suspend fun syncLiveExamsCatalog(): Response<LiveExamCatalogSyncResponse>

    @GET("sync/live-exam-archive/{examId}")
    suspend fun syncLiveExamArchive(@Path("examId") examId: Int): Response<LiveExamArchiveSyncResponse>

    @GET("corrections")
    suspend fun corrections(): Response<CorrectionsResponse>

    @GET("videos")
    suspend fun videos(): Response<VideosResponse>

    @GET("courses")
    suspend fun courses(): Response<CoursesResponse>

    @GET("live-exams/categories")
    suspend fun liveExamCategories(): Response<LiveExamCategoriesResponse>

    @GET("live-exams/subjects/{categoryId}")
    suspend fun liveExamSubjects(@Path("categoryId") categoryId: Int): Response<LiveExamSubjectsResponse>

    @GET("live-exams/list/{subjectId}")
    suspend fun liveExamsList(@Path("subjectId") subjectId: Int): Response<LiveExamListResponse>

    @POST("live-exams/{slug}/start")
    suspend fun startLiveExam(@Path("slug") slug: String): Response<StartLiveExamResponse>

    @POST("live-exams/submit")
    suspend fun submitLiveExam(@Body body: SubmitLiveExamRequest): Response<SubmitLiveExamResponse>

    @GET("live-exams/{slug}/result")
    suspend fun liveExamResult(@Path("slug") slug: String): Response<LiveExamResultResponse>

    @GET("live-exams/{slug}/merit-list")
    suspend fun liveExamMeritList(@Path("slug") slug: String): Response<LiveExamMeritResponse>

    @GET("user/dashboard")
    suspend fun userDashboard(): Response<UserDashboardResponse>
}
