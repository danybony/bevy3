package not.really.bevy2.data

import not.really.bevy2.data.model.ChapterRef
import not.really.bevy2.data.model.ChapterTeamMembership
import not.really.bevy2.data.model.Role
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ChapterChoiceTest {

    private fun membership(chapterId: Long, slug: String, departed: String? = null) = ChapterTeamMembership(
        id = chapterId * 10,
        chapter = ChapterRef(chapterId, slug, "Chapter $chapterId"),
        role = Role(Roles.ORGANIZER, "Organizer"),
        departureDate = departed,
    )

    private val milano = membership(1, "gdg-milano")
    private val cloudMilano = membership(2, "gdg-cloud-milano")
    private val both = listOf(milano, cloudMilano)

    private fun open(m: ChapterTeamMembership) = ChapterChoice.Open(m)

    @Test
    fun `the chapter in the typed URL wins`() {
        assertEquals(open(cloudMilano), chooseChapter(both, "https://gdg.community.dev/gdg-cloud-milano/"))
        assertEquals(open(cloudMilano), chooseChapter(both, "gdg.community.dev/gdg-cloud-milano"))
        assertEquals(open(cloudMilano), chooseChapter(both, " gdg.community.dev/GDG-Cloud-Milano/events/?x=1 "))
        assertEquals(open(milano), chooseChapter(both, "https://gdg.community.dev/gdg-milano"))
    }

    @Test
    fun `without a chapter in the URL it's the first active team`() {
        assertEquals(open(milano), chooseChapter(both, "gdg.community.dev"))
        assertEquals(open(milano), chooseChapter(both, "https://gdg.community.dev/"))
    }

    @Test
    fun `a chapter the user isn't on the team of is reported, not swapped for another`() {
        assertEquals(ChapterChoice.NotOnTeam("gdg-torino"), chooseChapter(both, "gdg.community.dev/gdg-torino"))
        assertEquals(ChapterChoice.NotOnTeam("gdg-cloud-milano"), chooseChapter(listOf(milano), "gdg.community.dev/gdg-cloud-milano/"))
    }

    @Test
    fun `teams the user left are skipped`() {
        val left = membership(1, "gdg-milano", departed = "2025-06-01")
        assertEquals(ChapterChoice.NotOnTeam("gdg-milano"), chooseChapter(listOf(left, cloudMilano), "gdg.community.dev/gdg-milano"))
        assertEquals(open(cloudMilano), chooseChapter(listOf(left, cloudMilano), "gdg.community.dev"))
        assertEquals(ChapterChoice.NoTeam, chooseChapter(listOf(left), "gdg.community.dev"))
        assertEquals(ChapterChoice.NoTeam, chooseChapter(emptyList(), "gdg.community.dev/gdg-milano"))
    }

    @Test
    fun `slug is the first path segment`() {
        assertEquals("gdg-milano", chapterSlug("https://gdg.community.dev/gdg-milano/events/123"))
        assertEquals("gdg-milano", chapterSlug("gdg.community.dev//gdg-milano"))
        assertNull(chapterSlug("gdg.community.dev"))
        assertNull(chapterSlug("https://gdg.community.dev/?ref=x"))
    }
}
