package not.really.bevy2.ui.common

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.animateDp
import androidx.compose.animation.core.spring
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Root [SharedTransitionScope] (set by MainScaffold). Null in previews / outside the nav graph. */
val LocalSharedTransitionScope = compositionLocalOf<SharedTransitionScope?> { null }

/**
 * AnimatedVisibilityScope of the *root* nav destination (home vs. attendee
 * detail). Tab destinations nested in the home don't override it, so shared
 * elements always pair across the root transition.
 */
val LocalRootVisibilityScope = compositionLocalOf<AnimatedVisibilityScope?> { null }

/**
 * Coil memory-cache key for an event banner. The card stores its bitmap under
 * it and the detail header uses it as placeholder, so the shared image is never
 * blank while the larger version loads.
 */
fun eventBannerCacheKey(eventId: Long) = "event-banner-$eventId"

/** Per-corner radii, so the image can morph between differently-rounded containers. */
data class Corners(val topStart: Dp, val topEnd: Dp, val bottomStart: Dp, val bottomEnd: Dp) {
    constructor(all: Dp) : this(all, all, all, all)
}

/** Event banner on the card (MaterialTheme.shapes.large). */
val CardImageCorners = Corners(20.dp)

/** Full-bleed header on the attendee screen: square top, extra-large bottom. */
val HeroImageCorners = Corners(0.dp, 0.dp, 32.dp, 32.dp)

// Expressive default-spatial spring for the bounds; slightly overshoots.
private val boundsSpring = spring(
    dampingRatio = 0.8f,
    stiffness = Spring.StiffnessMediumLow,
    visibilityThreshold = Rect.VisibilityThreshold,
)

/**
 * Shared event image: bounds move/resize between the event card and the
 * attendee header while the corner radii morph from [other] (the screen we
 * come from) to [own]. Falls back to a plain clip without a transition scope.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.sharedEventImage(eventId: Long, own: Corners, other: Corners): Modifier {
    val transitionScope = LocalSharedTransitionScope.current
    val visibilityScope = LocalRootVisibilityScope.current
    if (transitionScope == null || visibilityScope == null) return clip(own.shape())

    val transition = visibilityScope.transition
    // Critically damped: an overshooting spring would push 0dp corners negative (crash).
    val cornerSpec = spring<Dp>(dampingRatio = 1f, stiffness = Spring.StiffnessMediumLow)
    fun target(state: EnterExitState, pick: (Corners) -> Dp) = if (state == EnterExitState.Visible) pick(own) else pick(other)
    val ts by transition.animateDp({ cornerSpec }, label = "ts") { target(it, Corners::topStart) }
    val te by transition.animateDp({ cornerSpec }, label = "te") { target(it, Corners::topEnd) }
    val bs by transition.animateDp({ cornerSpec }, label = "bs") { target(it, Corners::bottomStart) }
    val be by transition.animateDp({ cornerSpec }, label = "be") { target(it, Corners::bottomEnd) }
    val shape = RoundedCornerShape(
        ts.coerceAtLeast(0.dp), te.coerceAtLeast(0.dp), be.coerceAtLeast(0.dp), bs.coerceAtLeast(0.dp),
    )

    return with(transitionScope) {
        this@sharedEventImage
            .sharedElement(
                sharedContentState = rememberSharedContentState(key = "event-image-$eventId"),
                animatedVisibilityScope = visibilityScope,
                boundsTransform = { _, _ -> boundsSpring },
                clipInOverlayDuringTransition = OverlayClip(shape),
            )
            .clip(shape)
    }
}

/** Shared event title: bounds animate between card and header; the two texts crossfade. */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.sharedEventTitle(eventId: Long): Modifier {
    val transitionScope = LocalSharedTransitionScope.current ?: return this
    val visibilityScope = LocalRootVisibilityScope.current ?: return this
    return with(transitionScope) {
        this@sharedEventTitle.sharedBounds(
            sharedContentState = rememberSharedContentState(key = "event-title-$eventId"),
            animatedVisibilityScope = visibilityScope,
            boundsTransform = { _, _ -> boundsSpring },
            resizeMode = SharedTransitionScope.ResizeMode.scaleToBounds(),
        )
    }
}

private fun Corners.shape() = RoundedCornerShape(topStart, topEnd, bottomEnd, bottomStart)
