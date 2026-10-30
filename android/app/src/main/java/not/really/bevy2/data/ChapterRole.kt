package not.really.bevy2.data

import not.really.bevy2.data.model.ChapterTeamMembership

/**
 * What the app lets each chapter role do. This narrows what `my-permission` grants
 * (a Team Member can have `event.add` on the server, for instance); screens need both.
 * It decides what the app offers: the server still enforces its own permissions.
 */
enum class ChapterRole {
    Organizer,
    TeamMember,
    CheckInStaff,
    ;

    /** Team tab. Bevy answers 403 on `chapter/<id>/team/` to anyone else. */
    val seesTeam: Boolean get() = this == Organizer

    /** Stats tab. With neither this nor Team there's only Events, and no navigation bar. */
    val seesStats: Boolean get() = this != CheckInStaff

    /** Create and edit events. */
    val canManageEvents: Boolean get() = this == Organizer

    /** Add, change and remove team members. */
    val canManageTeam: Boolean get() = seesTeam

    companion object {
        /**
         * The role on [chapterId], from `user/me/`. No current membership, or a role the
         * app doesn't know, gets the least access.
         */
        fun forChapter(memberships: List<ChapterTeamMembership>, chapterId: Long): ChapterRole {
            val membership = memberships.firstOrNull { it.chapter.id == chapterId && it.departureDate == null }
            return when (membership?.role?.id) {
                Roles.ORGANIZER -> Organizer
                Roles.TEAM_MEMBER -> TeamMember
                else -> CheckInStaff
            }
        }
    }
}
