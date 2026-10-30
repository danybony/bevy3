package not.really.bevy2.data

import not.really.bevy2.data.model.ChapterRef
import not.really.bevy2.data.model.ChapterTeamMembership
import not.really.bevy2.data.model.Role
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChapterRoleTest {

    private fun membership(chapterId: Long, roleId: Int, departed: String? = null) = ChapterTeamMembership(
        id = chapterId * 10,
        chapter = ChapterRef(chapterId, "chapter-$chapterId", "Chapter $chapterId"),
        role = Role(roleId, "Role $roleId"),
        departureDate = departed,
    )

    @Test
    fun `each role id maps to its role`() {
        assertEquals(ChapterRole.Organizer, ChapterRole.forChapter(listOf(membership(1, Roles.ORGANIZER)), 1))
        assertEquals(ChapterRole.TeamMember, ChapterRole.forChapter(listOf(membership(1, Roles.TEAM_MEMBER)), 1))
        assertEquals(ChapterRole.CheckInStaff, ChapterRole.forChapter(listOf(membership(1, Roles.CHECK_IN_STAFF)), 1))
    }

    @Test
    fun `the role is the one on the active chapter`() {
        val memberships = listOf(membership(1, Roles.ORGANIZER), membership(2, Roles.CHECK_IN_STAFF))
        assertEquals(ChapterRole.CheckInStaff, ChapterRole.forChapter(memberships, 2))
    }

    @Test
    fun `unknown roles and missing or past memberships get the least access`() {
        assertEquals(ChapterRole.CheckInStaff, ChapterRole.forChapter(listOf(membership(1, 99)), 1))
        assertEquals(ChapterRole.CheckInStaff, ChapterRole.forChapter(listOf(membership(2, Roles.ORGANIZER)), 1))
        assertEquals(ChapterRole.CheckInStaff, ChapterRole.forChapter(emptyList(), 1))
        val departed = membership(1, Roles.ORGANIZER, departed = "2025-01-01")
        assertEquals(ChapterRole.CheckInStaff, ChapterRole.forChapter(listOf(departed), 1))
    }

    @Test
    fun `only organizers manage events and the team, and only check-in staff lose the other tabs`() {
        assertTrue(ChapterRole.Organizer.canManageEvents && ChapterRole.Organizer.canManageTeam && ChapterRole.Organizer.seesAllTabs)
        assertFalse(ChapterRole.TeamMember.canManageEvents || ChapterRole.TeamMember.canManageTeam)
        assertTrue(ChapterRole.TeamMember.seesAllTabs)
        assertFalse(ChapterRole.CheckInStaff.canManageEvents || ChapterRole.CheckInStaff.canManageTeam || ChapterRole.CheckInStaff.seesAllTabs)
    }
}
