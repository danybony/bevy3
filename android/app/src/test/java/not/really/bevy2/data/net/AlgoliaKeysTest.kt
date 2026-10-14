package not.really.bevy2.data.net

import not.really.bevy2.data.model.AlgoliaSearchResponse
import not.really.bevy2.data.model.MemberHit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import kotlin.io.encoding.Base64

class AlgoliaKeysTest {

    private fun securedKey(params: String) = Base64.Default.encode(("a".repeat(64) + params).toByteArray())

    @Test
    fun `reads the restricted index from a secured key`() {
        val key = securedKey(
            "attributesToRetrieve=id%2Cfirst_name&restrictIndices=google_internal_accounts_user_index_production&validUntil=1791708266",
        )
        assertEquals("google_internal_accounts_user_index_production", AlgoliaKeys.restrictedIndex(key))
    }

    @Test
    fun `takes the first of several indices`() {
        val key = securedKey("restrictIndices=idx_a%2Cidx_b")
        assertEquals("idx_a", AlgoliaKeys.restrictedIndex(key))
    }

    @Test
    fun `returns null for keys without restrictions or garbage`() {
        assertNull(AlgoliaKeys.restrictedIndex(securedKey("validUntil=1")))
        assertNull(AlgoliaKeys.restrictedIndex("not base64 !!"))
    }

    @Test
    fun `parses member hits with string ids`() {
        val res = ApiFactory.json.decodeFromString<AlgoliaSearchResponse<MemberHit>>(
            """{"hits":[{"id":"12345","objectID":"12345","first_name":"Ada","last_name":"Lovelace",
               "company":"Analytical","title":"","avatar":"https://x/y.png","masked_email":"a***@x.com","url":"/u/1"}],
               "nbHits":1,"page":0}""",
        )
        val hit = res.hits.single()
        assertEquals(12345L, hit.userId)
        assertEquals("Ada Lovelace", hit.displayName)
        assertEquals("Analytical  ·  a***@x.com", hit.subtitle)
    }

    @Test
    fun `reads the app id from the community homepage`() {
        val html = "<script>\n  Globals.algolia_application_id         = 'AMJ1KW79KP';\n</script>"
        assertEquals("AMJ1KW79KP", AlgoliaKeys.appIdFromHtml(html))
        assertNull(AlgoliaKeys.appIdFromHtml("<html></html>"))
    }
}
