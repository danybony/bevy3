package not.really.bevy2.data.net

import java.net.URLDecoder
import kotlin.io.encoding.Base64

/**
 * Algolia "secured" API keys are base64(<64-char HMAC hex> + <query params>).
 * The params carry the key's restrictions, e.g. `restrictIndices=<index>`, so
 * the member index name can be read from the key Bevy hands out.
 */
object AlgoliaKeys {
    fun restrictedIndex(securedKey: String): String? = runCatching {
        val decoded = Base64.Default.decode(securedKey.trim()).decodeToString()
        decoded.drop(64)
            .split('&')
            .firstOrNull { it.startsWith("restrictIndices=") }
            ?.substringAfter('=')
            ?.let { URLDecoder.decode(it, "UTF-8") }
            ?.split(',')
            ?.firstOrNull { it.isNotBlank() }
    }.getOrNull()

    /**
     * The community site's HTML sets `Globals.algolia_application_id = '<id>'`
     * (public, no auth) — used when config/algolia/ rejects token auth.
     */
    fun appIdFromHtml(html: String): String? =
        Regex("""algolia_application_id\s*=\s*['"]([A-Za-z0-9]+)['"]""").find(html)?.groupValues?.get(1)

    /** Bevy's shared Algolia app (seen on every tenant so far); last-resort fallback. */
    const val DEFAULT_APP_ID = "AMJ1KW79KP"
}
