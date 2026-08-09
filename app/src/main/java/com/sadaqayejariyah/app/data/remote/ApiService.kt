package com.sadaqayejariyah.app.data.remote

import com.sadaqayejariyah.app.data.remote.dto.*
import okhttp3.MultipartBody
import retrofit2.Response
import retrofit2.http.*

/**
 * Retrofit surface for every endpoint in docs/BACKEND_API_SPEC.md. Every call returns a raw
 * [Response] so [safeApiCall] can inspect non-2xx bodies for the `{error:{code,message}}`
 * envelope and map it to [ApiResult.KnownError].
 */
interface ApiService {

    // --- Auth ---
    @POST("api/auth/register")
    suspend fun register(@Body body: RegisterRequestDto): Response<AuthResponseDto>

    @POST("api/auth/login")
    suspend fun login(@Body body: LoginRequestDto): Response<AuthResponseDto>

    @POST("api/auth/refresh")
    suspend fun refresh(@Body body: RefreshRequestDto): Response<RefreshResponseDto>

    @POST("api/auth/logout")
    suspend fun logout(@Body body: LogoutRequestDto): Response<Unit>

    @GET("api/auth/me")
    suspend fun me(): Response<UserDto>

    @PUT("api/auth/me")
    suspend fun updateMe(@Body body: UpdateMeRequestDto): Response<UserDto>

    @PUT("api/auth/me/phone")
    suspend fun changePhone(@Body body: ChangePhoneRequestDto): Response<UserDto>

    @POST("api/auth/password-reset/request")
    suspend fun requestPasswordReset(@Body body: PasswordResetRequestDto): Response<Unit>

    @POST("api/auth/password-reset/confirm")
    suspend fun confirmPasswordReset(@Body body: PasswordResetConfirmDto): Response<Unit>

    // --- Admin: users ---
    @GET("api/admin/users")
    suspend fun adminListUsers(
        @Query("search") search: String? = null,
        @Query("page") page: Int? = null,
    ): Response<AdminUserListResponseDto>

    @GET("api/admin/users/{id}")
    suspend fun adminGetUser(@Path("id") id: String): Response<UserDto>

    @POST("api/admin/users/{id}/block")
    suspend fun adminSetBlocked(@Path("id") id: String, @Body body: BlockUserRequestDto): Response<UserDto>

    @GET("api/admin/users/{id}/reset-codes")
    suspend fun adminGetResetCodes(@Path("id") id: String): Response<ResetCodeDto>

    @POST("api/admin/competitions/{id}/adjust")
    suspend fun adminAdjustSubmission(@Path("id") competitionId: String, @Body body: AdjustRequestDto): Response<SubmissionDto>

    // --- Competitions ---
    @GET("api/competitions")
    suspend fun listCompetitions(): Response<List<CompetitionDto>>

    @GET("api/competitions/{id}")
    suspend fun getCompetition(@Path("id") id: String): Response<CompetitionDto>

    @POST("api/competitions")
    suspend fun createCompetition(@Body body: CompetitionCreateRequestDto): Response<CompetitionDto>

    @PUT("api/competitions/{id}")
    suspend fun updateCompetition(@Path("id") id: String, @Body body: CompetitionCreateRequestDto): Response<CompetitionDto>

    @POST("api/competitions/{id}/archive")
    suspend fun archiveCompetition(@Path("id") id: String): Response<CompetitionDto>

    @POST("api/competitions/{id}/join")
    suspend fun joinCompetition(@Path("id") id: String): Response<Unit>

    @GET("api/competitions/{id}/participants")
    suspend fun getParticipants(@Path("id") id: String): Response<List<ParticipantDto>>

    @POST("api/competitions/{id}/participants/{userId}/ban")
    suspend fun banParticipant(@Path("id") id: String, @Path("userId") userId: String, @Body body: BanRequestDto): Response<Unit>

    @POST("api/competitions/{id}/submissions")
    suspend fun submit(@Path("id") id: String, @Body body: SubmitRequestDto): Response<SubmissionDto>

    @GET("api/competitions/{id}/submissions/me")
    suspend fun mySubmissions(@Path("id") id: String): Response<List<SubmissionDto>>

    @GET("api/competitions/{id}/leaderboard")
    suspend fun leaderboard(@Path("id") id: String, @Query("period") period: String): Response<List<LeaderboardEntryDto>>

    @GET("api/competitions/{id}/corrections")
    suspend fun listCorrections(@Path("id") id: String): Response<List<CorrectionDto>>

    @POST("api/competitions/{id}/corrections")
    suspend fun createCorrection(@Path("id") id: String, @Body body: CorrectionCreateRequestDto): Response<CorrectionDto>

    @POST("api/competitions/{id}/corrections/{cid}/approve")
    suspend fun approveCorrection(@Path("id") id: String, @Path("cid") correctionId: String, @Body body: CorrectionApproveRequestDto): Response<CorrectionDto>

    @POST("api/competitions/{id}/corrections/{cid}/reject")
    suspend fun rejectCorrection(@Path("id") id: String, @Path("cid") correctionId: String, @Body body: CorrectionRejectRequestDto): Response<CorrectionDto>

    @GET("api/competitions/{id}/announcements")
    suspend fun listAnnouncements(@Path("id") id: String): Response<List<AnnouncementDto>>

    @POST("api/competitions/{id}/announcements")
    suspend fun createAnnouncement(@Path("id") id: String, @Body body: AnnouncementCreateRequestDto): Response<AnnouncementDto>

    @DELETE("api/competitions/{id}/announcements/{aid}")
    suspend fun deleteAnnouncement(@Path("id") id: String, @Path("aid") announcementId: String): Response<Unit>

    // --- Blog ---
    @GET("api/blog")
    suspend fun listBlogPosts(): Response<List<BlogPostDto>>

    @GET("api/blog/{id}")
    suspend fun getBlogPost(@Path("id") id: String): Response<BlogPostDto>

    @POST("api/blog")
    suspend fun createBlogPost(@Body body: BlogPostCreateRequestDto): Response<BlogPostDto>

    @PUT("api/blog/{id}")
    suspend fun updateBlogPost(@Path("id") id: String, @Body body: BlogPostCreateRequestDto): Response<BlogPostDto>

    @DELETE("api/blog/{id}")
    suspend fun deleteBlogPost(@Path("id") id: String): Response<Unit>

    @GET("api/blog/bookmarks")
    suspend fun listBlogBookmarks(): Response<List<String>>

    @POST("api/blog/{id}/bookmark")
    suspend fun addBlogBookmark(@Path("id") id: String): Response<Unit>

    @DELETE("api/blog/{id}/bookmark")
    suspend fun removeBlogBookmark(@Path("id") id: String): Response<Unit>

    // --- Alerts (admin-authored popup broadcasts) ---
    @GET("api/alerts/active")
    suspend fun activeAlerts(): Response<List<AlertDto>>

    @POST("api/alerts/{id}/dismiss")
    suspend fun dismissAlert(@Path("id") id: String, @Body body: AlertDismissRequestDto): Response<Unit>

    @GET("api/admin/alerts")
    suspend fun adminListAlerts(): Response<List<AlertDto>>

    @GET("api/admin/alerts/{id}")
    suspend fun adminGetAlert(@Path("id") id: String): Response<AlertDto>

    @POST("api/admin/alerts")
    suspend fun adminCreateAlert(@Body body: AlertCreateRequestDto): Response<AlertDto>

    @PUT("api/admin/alerts/{id}")
    suspend fun adminUpdateAlert(@Path("id") id: String, @Body body: AlertCreateRequestDto): Response<AlertDto>

    @POST("api/admin/alerts/{id}/deactivate")
    suspend fun adminDeactivateAlert(@Path("id") id: String): Response<AlertDto>

    @DELETE("api/admin/alerts/{id}")
    suspend fun adminDeleteAlert(@Path("id") id: String): Response<Unit>

    // --- Image uploads (generic — currently backs alerts; deliberately reusable later) ---
    @Multipart
    @POST("api/admin/uploads/image")
    suspend fun uploadImage(@Part image: MultipartBody.Part): Response<ImageUploadResponseDto>

    // --- Notifications / device tokens ---
    @POST("api/device-tokens")
    suspend fun registerDeviceToken(@Body body: RegisterDeviceTokenRequestDto): Response<Unit>

    /** [token] is URL-encoded automatically by Retrofit's default (non-`encoded`) `@Path` behavior — FCM tokens can contain characters that need it. */
    @DELETE("api/device-tokens/{token}")
    suspend fun unregisterDeviceToken(@Path("token") token: String): Response<Unit>

    @GET("api/notifications")
    suspend fun listNotifications(
        @Query("page") page: Int? = null,
        @Query("pageSize") pageSize: Int? = null,
    ): Response<NotificationListResponseDto>

    @POST("api/notifications/{id}/read")
    suspend fun markNotificationRead(@Path("id") id: String): Response<Unit>

    @POST("api/notifications/read-all")
    suspend fun markAllNotificationsRead(): Response<Unit>

    // --- Offline sync ---
    @POST("api/sync/submissions/batch")
    suspend fun syncSubmissionsBatch(@Body body: BatchSubmissionRequestDto): Response<BatchSubmissionResponseDto>

    @GET("api/sync/competitions")
    suspend fun syncCompetitions(@Query("since") since: String): Response<SyncPullResponseDto>
}
