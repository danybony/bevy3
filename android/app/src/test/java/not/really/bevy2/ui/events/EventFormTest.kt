package not.really.bevy2.ui.events

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import not.really.bevy2.data.model.EventDetail
import not.really.bevy2.data.model.EventType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EventFormTest {

    private val types = listOf(
        EventType(49, "free-registration", "Free registration"),
        EventType(40, "external-registration", "External registration"),
    )

    private val event = EventDetail(
        id = 127107,
        title = "Modern Digital Identity",
        status = "Published",
        eventType = 49,
        descriptionShort = "Come si evolve l'autenticazione",
        description = "<p>L'evoluzione dell'identità <strong>digitale</strong>.</p><p>Seconda parte</p>",
        startDate = "2026-10-22T18:30:00+02:00",
        endDate = "2026-10-22T20:00:00+02:00",
        eventTimezone = "Europe/Paris",
        audienceType = "IN_PERSON",
        venueName = "Kalpa Srl",
        venueAddress = "39 Via Giosuè Carducci",
        venueCity = "Sesto San Giovanni",
        venueZipCode = "20099",
        venueCountry = "IT",
        totalCapacity = 1000,
        tags = listOf("AI", "Google Cloud"),
    )

    @Test
    fun `an untouched event has no changes`() {
        assertTrue(eventChanges(event, EventDraft.from(event), types).isEmpty())
    }

    @Test
    fun `only the edited field is sent`() {
        val draft = EventDraft.from(event).apply { title = "New title" }
        val changes = eventChanges(event, draft, types)
        assertEquals(setOf("title"), changes.keys)
        assertEquals(JsonPrimitive("New title"), changes["title"])
    }

    @Test
    fun `a formatted description is kept unless it is edited`() {
        val draft = EventDraft.from(event).apply { capacity = "80" }
        assertFalse("description" in eventChanges(event, draft, types))

        draft.description += "\n\nTerza parte"
        val sent = eventChanges(event, draft, types)["description"]
        assertEquals(
            JsonPrimitive("<p>L'evoluzione dell'identità digitale.</p><p>Seconda parte</p><p>Terza parte</p>"),
            sent,
        )
    }

    @Test
    fun `cleared fields are emptied on the server`() {
        val draft = EventDraft.from(event).apply {
            descriptionShort = ""
            tags = emptySet()
            capacity = ""
        }
        val changes = eventChanges(event, draft, types)
        assertEquals(JsonPrimitive(""), changes["description_short"])
        assertEquals(JsonArray(emptyList()), changes["tags"])
        assertTrue("total_capacity" in changes)
    }

    @Test
    fun `going online clears the venue`() {
        val draft = EventDraft.from(event).apply { format = EventFormat.Online }
        val changes = eventChanges(event, draft, types)
        assertEquals(JsonPrimitive("VIRTUAL"), changes["audience_type"])
        assertEquals(JsonPrimitive(""), changes["venue_name"])
        assertFalse("hide_location" in changes)
    }

    @Test
    fun `status, chapter and event type are never sent`() {
        val draft = EventDraft.from(event).apply { eventTypeId = 40; registrationUrl = "https://forms.gle/x" }
        val changes = eventChanges(event, draft, types)
        assertFalse("status" in changes || "chapter" in changes || "event_type" in changes)
    }

    @Test
    fun `dates round-trip in the event's time zone`() {
        val draft = EventDraft.from(event)
        assertEquals(18 * 60 + 30, draft.startMinutes)
        assertEquals("2026-10-22T18:30:00+02:00", isoIn(draft.timeZoneId, draft.startEpoch))
        assertEquals("2026-10-22T20:00:00+02:00", isoIn(draft.timeZoneId, draft.endEpoch))
    }

    @Test
    fun `descriptions convert between text and html`() {
        assertEquals("Uno & due\n\nTre\nquattro", plainTextFromHtml("<p>Uno &amp; due</p><p>Tre<br>quattro</p>"))
        assertEquals("<p>a &lt; b</p><p>c<br>d</p>", plainTextToHtml("a < b\n\nc\nd"))
    }
}
