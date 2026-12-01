package not.really.bevy2.data

import not.really.bevy2.data.model.ChapterTeamMembership

/** Chapter teams the user is still on (no departure date), in the order `user/me/` lists them. */
fun List<ChapterTeamMembership>.active(): List<ChapterTeamMembership> = filter { it.departureDate == null }

/**
 * The chapter to open after sign-in. A whole community shares one domain (`gdg.community.dev`),
 * so the chapter comes from the path of what the user typed (`gdg.community.dev/gdg-cloud-milano/`)
 * when it names one of their teams; otherwise it's the first active team. Null with no active team.
 */
fun chooseChapter(memberships: List<ChapterTeamMembership>, typedUrl: String): ChapterTeamMembership? {
    val active = memberships.active()
    val slug = chapterSlug(typedUrl)
    return active.firstOrNull { slug != null && it.chapter.slug.equals(slug, ignoreCase = true) }
        ?: active.firstOrNull()
}

/** The first path segment of a community URL, if any: `https://host/gdg-milano/events` → `gdg-milano`. */
internal fun chapterSlug(typedUrl: String): String? =
    typedUrl.trim()
        .substringAfter("://")
        .substringAfter('/', missingDelimiterValue = "")
        .substringBefore('?')
        .substringBefore('#')
        .split('/')
        .firstOrNull { it.isNotBlank() }
