package not.really.bevy2.data

import not.really.bevy2.data.model.ChapterTeamMembership

/** Chapter teams the user is still on (no departure date), in the order `user/me/` lists them. */
fun List<ChapterTeamMembership>.active(): List<ChapterTeamMembership> = filter { it.departureDate == null }

/** Which chapter to open after sign-in; see [chooseChapter]. */
sealed interface ChapterChoice {
    data class Open(val membership: ChapterTeamMembership) : ChapterChoice
    /** The typed address names a chapter ([slug]) the user isn't on the team of. */
    data class NotOnTeam(val slug: String) : ChapterChoice
    /** The user isn't on any chapter team. */
    data object NoTeam : ChapterChoice
}

/**
 * The chapter to open after sign-in. A whole community shares one domain (`gdg.community.dev`),
 * so the chapter comes from the path of what the user typed (`gdg.community.dev/gdg-cloud-milano/`).
 * Without a path it's the first active team. A path naming a chapter the user isn't on the team
 * of is an error rather than a silent switch to another chapter.
 */
fun chooseChapter(memberships: List<ChapterTeamMembership>, typedUrl: String): ChapterChoice {
    val active = memberships.active()
    if (active.isEmpty()) return ChapterChoice.NoTeam
    val slug = chapterSlug(typedUrl) ?: return ChapterChoice.Open(active.first())
    return active.firstOrNull { it.chapter.slug.equals(slug, ignoreCase = true) }
        ?.let { ChapterChoice.Open(it) }
        ?: ChapterChoice.NotOnTeam(slug)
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
