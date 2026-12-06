package com.t20mcq.app.data.remote

import com.t20mcq.app.data.remote.dto.*
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

interface T20ApiService {
    @POST("auth/login")
    suspend fun login(@Body body: LoginRequest): Response<AuthResponse>

    @POST("auth/register")
    suspend fun register(@Body body: RegisterRequest): Response<AuthResponse>

    @POST("auth/logout")
    suspend fun logout(): Response<BasicResponse>

    @GET("auth/me")
    suspend fun me(): Response<MeResponse>

    @GET("home")
    suspend fun home(): Response<HomeResponse>

    @GET("top-scorers")
    suspend fun topScorers(
        @Query("period") period: String = "daily",
        @Query("page") page: Int = 1,
        @Query("per_page") perPage: Int = 30
    ): Response<TopScorersListResponse>

    // Full Offline Sync
    @GET("sync/catalog")
    suspend fun syncCatalog(): Response<SyncCatalogResponse>

    @GET("sync/chapter/{chapterId}")
    suspend fun syncChapter(@Path("chapterId") chapterId: Int): Response<ChapterSyncResponse>

    @GET("sync/subject/{subjectId}")
    suspend fun syncSubject(@Path("subjectId") subjectId: Int): Response<SubjectSyncResponse>

    @GET("sync/model-test/{modelTestId}")
    suspend fun syncModelTest(@Path("modelTestId") modelTestId: Int): Response<ModelTestSyncResponse>

    @GET("sync/question-bank/{questionBankId}")
    suspend fun syncQuestionBank(@Path("questionBankId") questionBankId: Int): Response<QuestionBankSyncResponse>

    @GET("sync/blogs")
    suspend fun syncBlogs(@Query("limit") limit: Int = 50): Response<BlogsResponse>

    // Videos & Courses
    @GET("videos")
    suspend fun videos(@Query("subject_id") subjectId: Int? = null): Response<VideosResponse>

    @GET("courses")
    suspend fun courses(): Response<CoursesResponse>

    // Live Exams (Online Only)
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

    // Student Dashboard
    @GET("user/dashboard")
    suspend fun userDashboard(): Response<UserDashboardResponse>
}
