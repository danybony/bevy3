package not.really.bevy2.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * DTOs for the Bevy REST API, derived from reverse-engineering the legacy
 * organizer app plus the authenticated dashboard traffic. See
 * REVERSE_ENGINEERING.md for the endpoint map.
 */

// ---- Discovery: GET https://api.bevylabs.com/client/discovery?domain= ----

@Serializable
data class Discovery(
    @SerialName("api_root") val apiRoot: String,
    val url: String,
    val variation: String? = null,
    @SerialName("authentication_providers") val authenticationProviders: List<AuthProvider> = emptyList(),
)

@Serializable
data class AuthProvider(
    val name: String,
    @SerialName("provider_type") val providerType: String,
    @SerialName("login_url") val loginUrl: String,
    @SerialName("logout_url") val logoutUrl: String? = null,
    val external: Boolean = false,
)

// ---- Auth: POST {api_root}auth_token/ ----

@Serializable
data class AuthTokenRequest(val username: String, val password: String)

@Serializable
data class AuthTokenResponse(val token: String? = null)

// ---- Generic paginated envelope ----

@Serializable
data class Paginated<T>(
    val count: Int = 0,
    val results: List<T> = emptyList(),
    val pagination: Pagination? = null,
    @SerialName("status_counter") val statusCounter: Map<String, Int>? = null,
    /** Present on chapter/<id>/team/: secured Algolia key for the member index. */
    @SerialName("algolia_key") val algoliaKey: String? = null,
)

@Serializable
data class Pagination(
    @SerialName("current_page") val currentPage: Int? = null,
    @SerialName("next_page") val nextPage: Int? = null,
    @SerialName("previous_page") val previousPage: Int? = null,
    @SerialName("page_size") val pageSize: Int? = null,
)

// ---- user/me/ ----

@Serializable
data class UserMe(
    val id: Long,
    @SerialName("first_name") val firstName: String? = null,
    @SerialName("last_name") val lastName: String? = null,
    @SerialName("full_name") val fullName: String? = null,
    val email: String? = null,
    val avatar: Avatar? = null,
    @SerialName("chapter_teams") val chapterTeams: List<ChapterTeamMembership> = emptyList(),
    @SerialName("manages_multiple_chapters") val managesMultipleChapters: Boolean = false,
)

@Serializable
data class Avatar(
    @SerialName("thumbnail_url") val thumbnailUrl: String? = null,
    val url: String? = null,
) {
    /** Bevy sends `{}` when unset. */
    val best: String? get() = (thumbnailUrl ?: url)?.takeIf { it.startsWith("http") }
}

@Serializable
data class ChapterTeamMembership(
    val id: Long,
    val chapter: ChapterRef,
    val role: Role,
    @SerialName("departure_date") val departureDate: String? = null,
)

@Serializable
data class ChapterRef(
    val id: Long,
    val slug: String,
    val title: String,
    @SerialName("chapter_location") val chapterLocation: String? = null,
)

@Serializable
data class Role(
    val id: Int,
    val name: String,
    val description: String? = null,
)

// ---- Events ----

@Serializable
data class Event(
    val id: Long,
    val title: String,
    val status: String? = null,
    val completed: Boolean = false,
    @SerialName("start_date") val startDate: String? = null,
    @SerialName("end_date") val endDate: String? = null,
    @SerialName("event_type_title") val eventTypeTitle: String? = null,
    @SerialName("cropped_banner_url") val croppedBannerUrl: String? = null,
    @SerialName("is_virtual_event") val isVirtual: Boolean = false,
    val chapter: Long? = null,
    val url: String? = null,
    @SerialName("event_type_rsvp_only") val rsvpOnly: Boolean? = null,
    // Attendance counts carried on the event itself (past and upcoming).
    @Serializable(with = LenientIntSerializer::class) @SerialName("total_attendees") val totalAttendees: Int? = null,
    @Serializable(with = LenientIntSerializer::class) @SerialName("total_rsvps_sold") val totalRsvpsSold: Int? = null,
    @Serializable(with = LenientIntSerializer::class) @SerialName("total_tickets_sold") val totalTicketsSold: Int? = null,
    @Serializable(with = LenientIntSerializer::class) @SerialName("total_tickets") val totalTickets: Int? = null,
    @Serializable(with = LenientIntSerializer::class) @SerialName("checkin_count") val checkinCount: Int? = null,
) {
    /**
     * Registered people: RSVPs for RSVP-only events, tickets sold for ticketed
     * ones. The API fills these inconsistently across event types, so take the
     * largest that is present. Null when the event carries no counts at all.
     */
    val registeredCount: Int?
        get() = listOfNotNull(totalAttendees, totalRsvpsSold, totalTicketsSold).maxOrNull()

    /** Checked-in share of registered, 0..1, or null when nobody registered. */
    val checkInRate: Float?
        get() {
            val registered = registeredCount?.takeIf { it > 0 } ?: return null
            return ((checkinCount ?: 0).toFloat() / registered).coerceIn(0f, 1f)
        }
}

/** GET event_type/ — the registration kinds an event can use (e.g. 49 = Free registration). */
@Serializable
data class EventType(
    val id: Int,
    val slug: String,
    val title: String,
    val order: Int? = null,
)

/**
 * POST event/ — a new event. The app only creates drafts: nothing is announced
 * until the event is published from the Bevy dashboard. Null fields are left out
 * of the body (explicitNulls = false); required ones have no default so they are
 * always sent.
 */
@Serializable
data class CreateEventRequest(
    val chapter: Long,
    @SerialName("event_type") val eventType: Int,
    val status: String,
    val title: String,
    /** ISO 8601 with offset, e.g. 2027-12-15T18:30:00+01:00. */
    @SerialName("start_date") val startDate: String,
    @SerialName("end_date") val endDate: String,
    @SerialName("event_timezone") val eventTimezone: String,
    /** IN_PERSON, VIRTUAL or HYBRID. */
    @SerialName("audience_type") val audienceType: String,
    @SerialName("registration_required") val registrationRequired: Boolean,
    @SerialName("is_hidden") val isHidden: Boolean,
    @SerialName("description_short") val descriptionShort: String? = null,
    /** HTML. */
    val description: String? = null,
    val tags: List<String>? = null,
    @SerialName("venue_name") val venueName: String? = null,
    @SerialName("venue_address") val venueAddress: String? = null,
    @SerialName("venue_city") val venueCity: String? = null,
    @SerialName("venue_zip_code") val venueZipCode: String? = null,
    /** ISO 3166-1 alpha-2. */
    @SerialName("venue_country") val venueCountry: String? = null,
    @SerialName("hide_location") val hideLocation: Boolean? = null,
    @SerialName("virtual_venue_link") val virtualVenueLink: String? = null,
    @SerialName("total_capacity") val totalCapacity: Int? = null,
    /** External registration events: where people sign up. */
    @SerialName("use_external_ticketing") val useExternalTicketing: Boolean? = null,
    @SerialName("custom_tickets_url") val customTicketsUrl: String? = null,
)

/**
 * GET event/<id>/ — the editable side of an event (the list item [Event] carries
 * only what the cards need).
 */
@Serializable
data class EventDetail(
    val id: Long,
    val title: String,
    val status: String? = null,
    @SerialName("event_type") val eventType: Int? = null,
    @SerialName("description_short") val descriptionShort: String? = null,
    /** HTML. */
    val description: String? = null,
    @SerialName("start_date") val startDate: String? = null,
    @SerialName("end_date") val endDate: String? = null,
    @SerialName("event_timezone") val eventTimezone: String? = null,
    @SerialName("audience_type") val audienceType: String? = null,
    @SerialName("venue_name") val venueName: String? = null,
    @SerialName("venue_address") val venueAddress: String? = null,
    @SerialName("venue_city") val venueCity: String? = null,
    @SerialName("venue_zip_code") val venueZipCode: String? = null,
    @SerialName("venue_country") val venueCountry: String? = null,
    @SerialName("hide_location") val hideLocation: Boolean = false,
    @SerialName("virtual_venue_link") val virtualVenueLink: String? = null,
    @Serializable(with = LenientIntSerializer::class) @SerialName("total_capacity") val totalCapacity: Int? = null,
    @SerialName("registration_required") val registrationRequired: Boolean = true,
    @SerialName("is_hidden") val isHidden: Boolean = false,
    val tags: List<String> = emptyList(),
    @SerialName("use_external_ticketing") val useExternalTicketing: Boolean = false,
    @SerialName("custom_tickets_url") val customTicketsUrl: String? = null,
)

/** Values of [CreateEventRequest.status] / [Event.status]. */
object EventStatus {
    const val DRAFT = "Draft"
}

// ---- Attendees ----

@Serializable
data class Attendee(
    val id: Long,
    @SerialName("first_name") val firstName: String? = null,
    @SerialName("last_name") val lastName: String? = null,
    val email: String? = null,
    val title: String? = null,
    val company: String? = null,
    @SerialName("ticket_title") val ticketTitle: String? = null,
    @SerialName("is_checked_in") val isCheckedIn: Boolean = false,
) {
    val displayName: String get() = listOfNotNull(firstName, lastName).joinToString(" ").ifBlank { email ?: "Attendee #$id" }
}

/** POST attendee/?event=&chapter= — same body the legacy app sends (processAddPerson). */
@Serializable
data class AddAttendeesRequest(
    val attendees: List<NewAttendee>,
    val event: Long,
)

/** Title / company are omitted when null, like the legacy app does for empty fields. */
@Serializable
data class NewAttendee(
    @SerialName("first_name") val firstName: String,
    @SerialName("last_name") val lastName: String,
    val email: String,
    val title: String? = null,
    val company: String? = null,
)

/** PUT attendee/checkin/ — same body the legacy app sends; `is_checked_in = false` checks out. */
@Serializable
data class CheckinRequest(
    val event: Long,
    val attendees: List<CheckinEntry>,
)

// No default on isCheckedIn: the Json config omits default-valued fields, and
// the server needs the flag present.
@Serializable
data class CheckinEntry(
    val id: Long,
    @SerialName("is_checked_in") val isCheckedIn: Boolean,
)

// ---- Team ----

@Serializable
data class TeamMember(
    val id: Long,
    val user: TeamUser,
    val role: Role,
    val title: String? = null,
    val visible: Boolean = true,
    val order: Int = 0,
    @SerialName("is_chapter_leader") val isChapterLeader: Boolean = false,
    @SerialName("user_can_edit") val userCanEdit: Boolean = false,
)

@Serializable
data class TeamUser(
    val id: Long,
    @SerialName("first_name") val firstName: String? = null,
    @SerialName("last_name") val lastName: String? = null,
    val email: String? = null,
    val company: String? = null,
    val avatar: Avatar? = null,
) {
    val displayName: String get() = listOfNotNull(firstName, lastName).joinToString(" ").ifBlank { email ?: "User #$id" }
}

@Serializable
data class CreateTeamMemberRequest(
    val user: Long,
    val chapter: Long,
    val title: String,
    val role: Int,
    val visible: Boolean, // no default: default-valued fields aren't encoded
)

@Serializable
data class UpdateRoleRequest(val role: Int)

// ---- Chapter (stats signals) ----

@Serializable
data class Chapter(
    val id: Long,
    val title: String,
    val logo: Avatar? = null, // {url, thumbnail_url}
    @SerialName("cropped_banner_url") val croppedBannerUrl: String? = null,
    @SerialName("chapter_location") val chapterLocation: String? = null,
    val city: String? = null,
    @Serializable(with = LenientIntSerializer::class) @SerialName("members_count") val membersCount: Int? = null,
    @Serializable(with = LenientIntSerializer::class) @SerialName("upcoming_event_count") val upcomingEventCount: Int? = null,
    /** Months (of the last 12) that had at least one event — a count of months, not events. */
    @Serializable(with = LenientIntSerializer::class) @SerialName("monthly_events_last_12") val monthlyEventsLast12: Int? = null,
    /** Months of the last 12 the chapter existed for (< 12 for young chapters). */
    @Serializable(with = LenientIntSerializer::class) @SerialName("available_months_last_12") val availableMonthsLast12: Int? = null,
    /** monthlyEventsLast12 / availableMonthsLast12, as a percentage. */
    @SerialName("event_activity_percentage_last_12") val eventActivityPercentageLast12: Double? = null,
    @Serializable(with = LenientIntSerializer::class) @SerialName("total_tickets_sold_lifetime") val totalTicketsSoldLifetime: Int? = null,
    @SerialName("health_indicator") val healthIndicator: List<Int>? = null,
)

// ---- Member search (Algolia) ----

/** GET config/algolia/ */
@Serializable
data class AlgoliaConfig(
    @SerialName("application_id") val applicationId: String,
    @SerialName("index_prefix") val indexPrefix: String? = null,
    @SerialName("index_suffix") val indexSuffix: String? = null,
)

@Serializable
data class AlgoliaQuery(val params: String)

@Serializable
data class AlgoliaSearchResponse<T>(
    val hits: List<T> = emptyList(),
    val nbHits: Int = 0,
)

/** A hit in the community user index (`<prefix>_internal_accounts_user_index_<suffix>`). */
@Serializable
data class MemberHit(
    val id: String,
    @SerialName("first_name") val firstName: String? = null,
    @SerialName("last_name") val lastName: String? = null,
    val title: String? = null,
    val company: String? = null,
    val avatar: String? = null,
    @SerialName("masked_email") val maskedEmail: String? = null,
) {
    val userId: Long? get() = id.toLongOrNull()
    val displayName: String get() = listOfNotNull(firstName, lastName).joinToString(" ").ifBlank { "User #$id" }
    val avatarUrl: String? get() = avatar?.takeIf { it.startsWith("http") }
    val subtitle: String get() = listOfNotNull(
        listOfNotNull(title?.takeIf { it.isNotBlank() }, company?.takeIf { it.isNotBlank() }).joinToString(" · ").ifBlank { null },
        maskedEmail?.takeIf { it.isNotBlank() },
    ).joinToString("  ·  ")
}
