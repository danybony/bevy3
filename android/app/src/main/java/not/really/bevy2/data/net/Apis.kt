package not.really.bevy2.data.net

import not.really.bevy2.data.model.AlgoliaConfig
import not.really.bevy2.data.model.AlgoliaQuery
import not.really.bevy2.data.model.AlgoliaSearchResponse
import not.really.bevy2.data.model.AddAttendeesRequest
import not.really.bevy2.data.model.Attendee
import not.really.bevy2.data.model.AuthTokenRequest
import not.really.bevy2.data.model.AuthTokenResponse
import not.really.bevy2.data.model.Chapter
import not.really.bevy2.data.model.CheckinRequest
import not.really.bevy2.data.model.CreateEventRequest
import not.really.bevy2.data.model.CreateTeamMemberRequest
import not.really.bevy2.data.model.Discovery
import not.really.bevy2.data.model.Event
import not.really.bevy2.data.model.EventDetail
import not.really.bevy2.data.model.EventType
import not.really.bevy2.data.model.Paginated
import not.really.bevy2.data.model.Role
import not.really.bevy2.data.model.TeamMember
import not.really.bevy2.data.model.UpdateRoleRequest
import not.really.bevy2.data.model.MemberHit
import not.really.bevy2.data.model.UserMe
import kotlinx.serialization.json.JsonObject
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

/** Global, tenant-independent discovery service on api.bevylabs.com. */
interface DiscoveryApi {
    @GET("client/discovery")
    suspend fun discover(@Query("domain") domain: String): Discovery
}

/** Algolia search REST API (`https://<appId>-dsn.algolia.net/`). */
interface AlgoliaApi {
    @POST("1/indexes/{index}/query")
    suspend fun query(
        @Path("index") index: String,
        @Header("X-Algolia-Application-Id") appId: String,
        @Header("X-Algolia-API-Key") apiKey: String,
        @Header("Referer") referer: String?, // community site, like the dashboard sends
        @Body body: AlgoliaQuery,
    ): AlgoliaSearchResponse<MemberHit>
}

/**
 * Per-tenant Bevy API. Base URL is the `api_root` returned by discovery
 * (e.g. https://gdg.community.dev/api/). All calls carry the auth + version
 * headers added by [AuthInterceptor].
 */
interface BevyApi {

    @POST("auth_token/")
    suspend fun authToken(@Body body: AuthTokenRequest): AuthTokenResponse

    @GET("user/me/")
    suspend fun me(): UserMe

    @GET("chapter/{id}/")
    suspend fun chapter(@Path("id") chapterId: Long): Chapter

    @GET("chapter/{id}/my-permission/")
    suspend fun myPermissions(@Path("id") chapterId: Long): Map<String, List<String>>

    /** Algolia app id + index naming (the member-search key comes from team/). */
    @GET("config/algolia/")
    suspend fun algoliaConfig(): AlgoliaConfig

    @GET("chapter_role/")
    suspend fun roles(@Query("page_size") pageSize: Int = 100): Paginated<Role>

    // ---- Events ----
    @GET("event/")
    suspend fun events(
        @Query("chapter") chapterId: Long,
        @Query("checkin") checkin: String? = null,
        @Query("status") status: String? = null,
        @Query("order_by") orderBy: String = "-start_date",
        @Query("page_size") pageSize: Int = 50,
        @Query("page") page: Int = 1,
    ): Paginated<Event>

    @POST("event/")
    suspend fun createEvent(@Body body: CreateEventRequest): Event

    /** The dashboard reads a single event with chapter + event repeated as query params. */
    @GET("event/{id}/")
    suspend fun event(
        @Path("id") eventId: Long,
        @Query("chapter") chapterId: Long,
        @Query("event") event: Long = eventId,
    ): EventDetail

    /** Partial update: only the fields in [changes] are touched. */
    @PATCH("event/{id}/")
    suspend fun updateEvent(@Path("id") eventId: Long, @Body changes: JsonObject): EventDetail

    @GET("event_type/")
    suspend fun eventTypes(@Query("chapter") chapterId: Long): Paginated<EventType>

    /** The fixed tag vocabulary events can use (plain strings). */
    @GET("event/tag/")
    suspend fun eventTags(): Paginated<String>

    // ---- Attendees ----
    @GET("attendee/")
    suspend fun attendees(
        @Query("event") eventId: Long,
        @Query("chapter") chapterId: Long,
        @Query("fields") fields: String = DEFAULT_ATTENDEE_FIELDS,
        @Query("page_size") pageSize: Int = 200,
        @Query("page") page: Int = 1,
    ): Paginated<Attendee>

    @POST("attendee/")
    suspend fun addAttendees(
        @Query("event") eventId: Long,
        @Query("chapter") chapterId: Long,
        @Body body: AddAttendeesRequest,
    ): retrofit2.Response<okhttp3.ResponseBody>

    @PUT("attendee/checkin/")
    suspend fun checkin(@Body body: CheckinRequest): retrofit2.Response<Unit>

    // ---- Team ----
    @GET("chapter/{id}/team/")
    suspend fun team(
        @Path("id") chapterId: Long,
        @Query("page_size") pageSize: Int = 100,
        @Query("page") page: Int = 1,
    ): Paginated<TeamMember>

    @POST("chapter/{id}/team/")
    suspend fun addTeamMember(
        @Path("id") chapterId: Long,
        @Body body: CreateTeamMemberRequest,
    ): TeamMember

    @PATCH("chapter/{id}/team/{memberId}/")
    suspend fun updateTeamMemberRole(
        @Path("id") chapterId: Long,
        @Path("memberId") memberId: Long,
        @Body body: UpdateRoleRequest,
    ): TeamMember

    @DELETE("chapter/{id}/team/{memberId}/")
    suspend fun removeTeamMember(
        @Path("id") chapterId: Long,
        @Path("memberId") memberId: Long,
    ): retrofit2.Response<Unit>

    companion object {
        const val DEFAULT_ATTENDEE_FIELDS =
            "email,first_name,id,is_checked_in,last_name,ticket_title,title,company"
    }
}
