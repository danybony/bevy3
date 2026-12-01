package not.really.bevy2.data

import not.really.bevy2.BuildConfig
import not.really.bevy2.R
import not.really.bevy2.data.model.AddAttendeesRequest
import not.really.bevy2.data.model.AlgoliaQuery
import not.really.bevy2.data.model.Attendee
import not.really.bevy2.data.model.AuthTokenRequest
import not.really.bevy2.data.model.Chapter
import not.really.bevy2.data.model.ChapterTeamMembership
import not.really.bevy2.data.model.CheckinEntry
import not.really.bevy2.data.model.CheckinRequest
import not.really.bevy2.data.model.CreateEventRequest
import not.really.bevy2.data.model.CreateTeamMemberRequest
import not.really.bevy2.data.model.Discovery
import not.really.bevy2.data.model.Event
import not.really.bevy2.data.model.EventDetail
import not.really.bevy2.data.model.EventType
import not.really.bevy2.data.model.MemberHit
import not.really.bevy2.data.model.NewAttendee
import not.really.bevy2.data.model.Role
import not.really.bevy2.data.model.TeamMember
import not.really.bevy2.data.model.UpdateRoleRequest
import not.really.bevy2.data.model.UserMe
import not.really.bevy2.data.net.AlgoliaApi
import not.really.bevy2.data.net.AlgoliaKeys
import not.really.bevy2.data.net.ApiFactory
import not.really.bevy2.data.net.BevyApi
import not.really.bevy2.data.net.DiscoveryApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.Request
import retrofit2.HttpException
import java.net.URLEncoder

/**
 * Single entry point for data. Owns the current [Session] and lazily rebuilds
 * the tenant [BevyApi] whenever the session (token / api_root) changes.
 */
class BevyRepository(private val store: SessionStore) {

    @Volatile private var current: Session? = null
    @Volatile private var api: BevyApi? = null

    private val _authState = MutableStateFlow<Session?>(null)
    /** Emits the current session (null = logged out). Drives top-level routing. */
    val authState = _authState.asStateFlow()

    private val _activeChapter = MutableStateFlow<ChapterContext?>(null)
    val activeChapter = _activeChapter.asStateFlow()

    private val _chapterInfo = MutableStateFlow<Chapter?>(null)
    /** Last loaded details of the active chapter (logo, banner, location …), shared by screens. */
    val chapterInfo = _chapterInfo.asStateFlow()

    private val _chapterRole = MutableStateFlow<ChapterRole?>(null)
    /** The user's role on the active chapter; null until known, which screens treat as least access. */
    val chapterRole = _chapterRole.asStateFlow()

    data class ChapterContext(val id: Long, val title: String)

    private val _memberships = MutableStateFlow<List<ChapterTeamMembership>>(emptyList())
    /** The user's active chapter teams, from `user/me/`; empty until known. Feeds the chapter switcher. */
    val memberships = _memberships.asStateFlow()

    /** Member-search settings; fetched lazily, reset when the session or chapter changes. */
    private data class MemberSearchConfig(val appId: String, val key: String, val index: String)
    @Volatile private var memberSearch: MemberSearchConfig? = null
    @Volatile private var algolia: Pair<String, AlgoliaApi>? = null

    private val discoveryApi: DiscoveryApi =
        ApiFactory.discoveryApi(BuildConfig.DISCOVERY_BASE_URL)

    /** Call once on app start with the persisted session (may be null). */
    fun bind(session: Session?) {
        current = session
        memberSearch = null
        _chapterInfo.value = null
        api = session?.let { s -> ApiFactory.bevyApi(s.apiRoot) { current?.token } }
        _activeChapter.value = session
            ?.takeIf { it.chapterId > 0 }
            ?.let { ChapterContext(it.chapterId, it.chapterTitle) }
        _chapterRole.value = session?.role
        _memberships.value = emptyList()
        _authState.value = session
    }

    private fun requireApi(): BevyApi =
        api ?: error("Not authenticated")

    fun requireChapterId(): Long =
        _activeChapter.value?.id ?: error("No chapter selected")

    // ---- Auth / discovery ----

    /** Looks up a community and remembers it as the one to offer at the next sign-in. */
    suspend fun discover(domain: String): Result<Discovery> = runCatching {
        val host = normalizeDomain(domain)
        discoveryApi.discover(host).also { store.saveLastCommunity(host) }
    }

    /** The community to offer on the login screen: the last one used, else [DEFAULT_COMMUNITY]. */
    suspend fun lastCommunity(): String =
        store.lastCommunity.first()?.takeIf { it.isNotBlank() } ?: DEFAULT_COMMUNITY

    /**
     * Password login against {api_root}auth_token/. [typedUrl] is what the user entered on the
     * login screen; its path picks the chapter (see [chooseChapter]).
     */
    suspend fun loginWithPassword(
        discovery: Discovery,
        communityUrl: String,
        typedUrl: String,
        username: String,
        password: String,
    ): Result<Session> = runCatching {
        val tenantApi = ApiFactory.bevyApi(discovery.apiRoot) { null }
        val token = tenantApi.authToken(AuthTokenRequest(username, password)).token
            ?: throw UserFacingException(R.string.error_no_token)
        completeLogin(discovery, communityUrl, typedUrl, token)
    }

    /** SSO / dev path: a token obtained out-of-band (deep link or paste). */
    suspend fun loginWithToken(
        discovery: Discovery,
        communityUrl: String,
        typedUrl: String,
        token: String,
    ): Result<Session> = runCatching {
        completeLogin(discovery, communityUrl, typedUrl, token)
    }

    private suspend fun completeLogin(
        discovery: Discovery,
        communityUrl: String,
        typedUrl: String,
        token: String,
    ): Session {
        // Build a temporary api with the fresh token to resolve the user's chapter.
        val tempToken = token
        val tempApi = ApiFactory.bevyApi(discovery.apiRoot) { tempToken }
        val me = tempApi.me()
        val membership = when (val choice = chooseChapter(me.chapterTeams, typedUrl)) {
            is ChapterChoice.Open -> choice.membership
            is ChapterChoice.NotOnTeam -> throw UserFacingException(R.string.error_not_on_chapter_team, choice.slug)
            ChapterChoice.NoTeam -> throw UserFacingException(R.string.error_not_on_team)
        }
        val session = Session(
            token = token,
            apiRoot = discovery.apiRoot,
            communityUrl = communityUrl,
            chapterId = membership.chapter.id,
            chapterTitle = membership.chapter.title,
            role = ChapterRole.forChapter(me.chapterTeams, membership.chapter.id),
        )
        store.save(session)
        bind(session)
        _memberships.value = me.chapterTeams.active()
        return session
    }

    /**
     * Switches to another of the user's chapters. The role comes from the known memberships, so
     * the right tabs show straight away; [refreshChapterRole] confirms it.
     */
    suspend fun selectChapter(id: Long, title: String) {
        if (id == current?.chapterId) return
        val known = _memberships.value
        val role = if (known.any { it.chapter.id == id }) ChapterRole.forChapter(known, id) else null
        store.updateChapter(id, title)
        role?.let { store.updateRole(it) }
        current = current?.copy(chapterId = id, chapterTitle = title, role = role)
        _chapterRole.value = role
        memberSearch = null
        _chapterInfo.value = null
        _activeChapter.value = ChapterContext(id, title)
    }

    suspend fun logout() {
        store.clear()
        bind(null)
    }

    // ---- Reads ----

    suspend fun me(): Result<UserMe> = runCatching { requireApi().me() }

    /**
     * Re-reads the role from `user/me/`, since it can change after sign-in. On failure
     * (e.g. offline) the last known role stays.
     */
    suspend fun refreshChapterRole() {
        val session = current ?: return
        val me = me().getOrNull() ?: return
        // Signed out while the request was running.
        if (current?.token != session.token) return
        _memberships.value = me.chapterTeams.active()
        // Switched chapter while the request was running.
        if (current?.chapterId != session.chapterId) return
        val role = ChapterRole.forChapter(me.chapterTeams, session.chapterId)
        current = current?.copy(role = role)
        _chapterRole.value = role
        store.updateRole(role)
    }

    suspend fun myPermissions(): Result<Map<String, List<String>>> =
        runCatching { requireApi().myPermissions(requireChapterId()) }

    suspend fun chapter(): Result<Chapter> =
        runCatching { requireApi().chapter(requireChapterId()) }
            .onSuccess { _chapterInfo.value = it }

    suspend fun roles(): Result<List<Role>> =
        runCatching { requireApi().roles().results }

    suspend fun events(checkinOnly: Boolean): Result<List<Event>> = runCatching {
        requireApi().events(
            chapterId = requireChapterId(),
            checkin = if (checkinOnly) "True" else null,
        ).results
    }

    suspend fun eventTypes(): Result<List<EventType>> = runCatching {
        requireApi().eventTypes(requireChapterId()).results.sortedBy { it.order ?: Int.MAX_VALUE }
    }

    suspend fun eventTags(): Result<List<String>> = runCatching { requireApi().eventTags().results }

    suspend fun eventDetail(eventId: Long): Result<EventDetail> =
        runCatching { requireApi().event(eventId, requireChapterId()) }

    suspend fun attendees(eventId: Long): Result<List<Attendee>> = runCatching {
        requireApi().attendees(eventId = eventId, chapterId = requireChapterId()).results
    }

    suspend fun team(): Result<List<TeamMember>> =
        runCatching { requireApi().team(requireChapterId()).results }

    /** Event status breakdown (Draft/Published/Live/Completed/Canceled …). */
    suspend fun eventStatusCounter(): Result<Map<String, Int>> = runCatching {
        requireApi().events(chapterId = requireChapterId(), pageSize = 1).statusCounter ?: emptyMap()
    }

    /**
     * Most recent past events with their attendance counts. "Past" is the
     * Completed lifecycle status — the API ignores date-range filters.
     */
    suspend fun pastEvents(limit: Int = 25): Result<List<Event>> = runCatching {
        requireApi().events(
            chapterId = requireChapterId(),
            status = "Completed",
            orderBy = "-start_date",
            pageSize = limit,
        ).results
    }

    /**
     * Searches community members by name / company / title (the dashboard's
     * Algolia user index). The secured key comes from chapter/<id>/team/; it
     * expires (~1 year), so a 403 refreshes it once.
     */
    suspend fun searchMembers(query: String, limit: Int = 8): Result<List<MemberHit>> = runCatching {
        val params = "query=${URLEncoder.encode(query, "UTF-8")}&hitsPerPage=$limit"
        suspend fun run(cfg: MemberSearchConfig) =
            algoliaFor(cfg.appId).query(cfg.index, cfg.appId, cfg.key, communitySite()?.let { "$it/" }, AlgoliaQuery(params)).hits
        val cfg = memberSearchConfig()
        try {
            run(cfg)
        } catch (e: HttpException) {
            if (e.code() != 403) throw UserFacingException(R.string.error_member_search, "HTTP ${e.code()}", cause = e)
            // Expired / rotated key: fetch a fresh one and retry once.
            memberSearch = null
            try {
                run(memberSearchConfig())
            } catch (e2: HttpException) {
                throw UserFacingException(R.string.error_member_search, "HTTP ${e2.code()}", cause = e2)
            }
        }
    }

    private suspend fun memberSearchConfig(): MemberSearchConfig {
        memberSearch?.let { return it }
        val api = requireApi()
        val key = runCatching { api.team(requireChapterId(), pageSize = 1).algoliaKey }
            .getOrElse { throw UserFacingException(R.string.error_member_search, it.httpCode(), cause = it) }
            ?: throw UserFacingException(R.string.error_member_search, "no key")
        // config/algolia/ only accepts browser sessions (403 with token auth), so it's optional.
        val config = runCatching { api.algoliaConfig() }.getOrNull()
        val appId = config?.applicationId ?: appIdFromCommunitySite() ?: AlgoliaKeys.DEFAULT_APP_ID
        val index = AlgoliaKeys.restrictedIndex(key)
            ?: config?.let { "${it.indexPrefix}_internal_accounts_user_index_${it.indexSuffix}" }
            ?: throw UserFacingException(R.string.error_member_search, "no index")
        return MemberSearchConfig(appId, key, index).also { memberSearch = it }
    }

    /** Reads the Algolia app id from the community homepage (public HTML). */
    private suspend fun appIdFromCommunitySite(): String? = withContext(Dispatchers.IO) {
        val site = communitySite() ?: return@withContext null
        runCatching {
            ApiFactory.plainClient.newCall(Request.Builder().url("$site/").build()).execute().use { resp ->
                resp.body?.string()?.let(AlgoliaKeys::appIdFromHtml)
            }
        }.getOrNull()
    }

    /** "https://gdg.community.dev" from api_root "https://gdg.community.dev/api/". */
    private fun communitySite(): String? =
        current?.apiRoot?.substringBefore("/api")?.takeIf { it.startsWith("http") }

    private fun Throwable.httpCode(): String = (this as? HttpException)?.let { "HTTP ${it.code()}" } ?: (message ?: "error")

    private fun algoliaFor(appId: String): AlgoliaApi =
        algolia?.takeIf { it.first == appId }?.second
            ?: ApiFactory.algoliaApi(appId).also { algolia = appId to it }

    // ---- Writes ----

    /** Adds a walk-in attendee to the event (POST attendee/?event=&chapter=). */
    suspend fun addAttendee(eventId: Long, attendee: NewAttendee): Result<Unit> = runCatching {
        val resp = requireApi().addAttendees(
            eventId = eventId,
            chapterId = requireChapterId(),
            body = AddAttendeesRequest(attendees = listOf(attendee), event = eventId),
        )
        resp.body()?.close()
        if (!resp.isSuccessful) {
            val detail = resp.errorBody()?.string()?.take(300)?.takeIf { it.isNotBlank() }
            throw UserFacingException(R.string.error_save_attendee, "${resp.code()}" + (detail?.let { ": $it" } ?: ""))
        }
    }

    /**
     * Bulk check-in / check-out: PUT attendee/checkin/ with
     * {event, attendees: [{id, is_checked_in}]}; `checkedIn = false` undoes a check-in.
     */
    suspend fun setCheckedIn(eventId: Long, attendeeIds: List<Long>, checkedIn: Boolean): Result<Unit> = runCatching {
        val body = CheckinRequest(eventId, attendeeIds.map { CheckinEntry(id = it, isCheckedIn = checkedIn) })
        val resp = requireApi().checkin(body)
        if (!resp.isSuccessful) {
            val detail = resp.errorBody()?.string()?.take(200)?.takeIf { it.isNotBlank() }
            val message = if (checkedIn) R.string.error_checkin else R.string.error_undo_checkin
            throw UserFacingException(message, "${resp.code()}" + (detail?.let { ": $it" } ?: ""))
        }
    }

    /**
     * Creates an event in the active chapter. [build] gets the chapter id; a 400
     * comes back as the server's field errors ("start_date: Invalid value.").
     */
    suspend fun createEvent(build: (chapterId: Long) -> CreateEventRequest): Result<Event> = runCatching {
        try {
            requireApi().createEvent(build(requireChapterId()))
        } catch (e: HttpException) {
            throw UserFacingException(R.string.error_create_event, e.fieldErrors() ?: "HTTP ${e.code()}", cause = e)
        }
    }

    /** Changes only the fields in [changes] (PATCH); a 400 comes back as the server's field errors. */
    suspend fun updateEvent(eventId: Long, changes: JsonObject): Result<EventDetail> = runCatching {
        try {
            requireApi().updateEvent(eventId, changes)
        } catch (e: HttpException) {
            throw UserFacingException(R.string.error_save_event, e.fieldErrors() ?: "HTTP ${e.code()}", cause = e)
        }
    }

    /** DRF validation errors ({"field": ["message"]}) as one line, or null if the body isn't that shape. */
    private fun HttpException.fieldErrors(): String? = runCatching {
        val body = response()?.errorBody()?.string() ?: return null
        val errors = ApiFactory.json.parseToJsonElement(body).jsonObject
        errors.entries.joinToString("; ") { (field, value) ->
            val messages = (value as? JsonArray)?.joinToString(" ") { it.jsonPrimitive.content }
                ?: value.jsonPrimitive.content
            if (field == "detail" || field == "non_field_errors") messages else "$field: $messages"
        }.takeIf { it.isNotBlank() }
    }.getOrNull()

    /** Add a chapter team member in a given role (3 = Check-in Staff). */
    suspend fun addTeamMember(userId: Long, roleId: Int, title: String): Result<TeamMember> =
        runCatching {
            val chapterId = requireChapterId()
            requireApi().addTeamMember(
                chapterId,
                CreateTeamMemberRequest(user = userId, chapter = chapterId, title = title, role = roleId, visible = true),
            )
        }

    suspend fun changeTeamMemberRole(memberId: Long, roleId: Int): Result<TeamMember> =
        runCatching { requireApi().updateTeamMemberRole(requireChapterId(), memberId, UpdateRoleRequest(roleId)) }

    suspend fun removeTeamMember(memberId: Long): Result<Unit> = runCatching {
        val resp = requireApi().removeTeamMember(requireChapterId(), memberId)
        if (!resp.isSuccessful) throw UserFacingException(R.string.error_remove_member, "HTTP ${resp.code()}")
    }

    private fun normalizeDomain(input: String): String =
        input.trim()
            .removePrefix("https://")
            .removePrefix("http://")
            .substringBefore('/')
}

/** Google Developer Groups, the community the app is mostly used with. */
const val DEFAULT_COMMUNITY = "gdg.community.dev"

/** Role ids confirmed from chapter_role/. */
object Roles {
    const val ORGANIZER = 1
    const val TEAM_MEMBER = 2
    const val CHECK_IN_STAFF = 3
}
