package not.really.bevy2.data.model

import not.really.bevy2.data.net.ApiFactory
import kotlinx.serialization.encodeToString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ModelsJsonTest {
    private val json = ApiFactory.json

    @Test
    fun `event counts tolerate booleans, strings and nulls`() {
        // Shape seen live: RSVP-only events send total_tickets_sold = false.
        val event = json.decodeFromString<Event>(
            """{"id":1,"title":"Meetup","total_tickets":0,"total_tickets_sold":false,
               "total_rsvps_sold":0,"total_attendees":"42","checkin_count":30.0,"members_count":null}""",
        )
        assertNull(event.totalTicketsSold)
        assertEquals(0, event.totalTickets)
        assertEquals(42, event.totalAttendees)
        assertEquals(30, event.checkinCount)
        assertEquals(42, event.registeredCount)
    }

    @Test
    fun `missing counts stay null`() {
        val event = json.decodeFromString<Event>("""{"id":2,"title":"Draft"}""")
        assertNull(event.registeredCount)
        assertNull(event.checkInRate)
    }

    @Test
    fun `check-in body matches the legacy app`() {
        val body = json.encodeToString(CheckinRequest(event = 7, attendees = listOf(CheckinEntry(id = 99, isCheckedIn = true))))
        assertEquals("""{"event":7,"attendees":[{"id":99,"is_checked_in":true}]}""", body)
    }

    @Test
    fun `check-out body sends is_checked_in false`() {
        val body = json.encodeToString(CheckinRequest(event = 7, attendees = listOf(CheckinEntry(id = 99, isCheckedIn = false))))
        assertEquals("""{"event":7,"attendees":[{"id":99,"is_checked_in":false}]}""", body)
    }

    @Test
    fun `add-attendee body matches the legacy app and omits empty optionals`() {
        val body = json.encodeToString(
            AddAttendeesRequest(
                attendees = listOf(NewAttendee(firstName = "Ada", lastName = "Lovelace", email = "ada@example.com")),
                event = 7,
            ),
        )
        assertEquals(
            """{"attendees":[{"first_name":"Ada","last_name":"Lovelace","email":"ada@example.com"}],"event":7}""",
            body,
        )
        val full = json.encodeToString(NewAttendee("Ada", "Lovelace", "ada@example.com", title = "CTO", company = "Analytical"))
        assertEquals("""{"first_name":"Ada","last_name":"Lovelace","email":"ada@example.com","title":"CTO","company":"Analytical"}""", full)
    }
}
