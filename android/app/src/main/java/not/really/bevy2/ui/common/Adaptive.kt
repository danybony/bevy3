package not.really.bevy2.ui.common

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.material3.adaptive.layout.AnimatedPane
import androidx.compose.material3.adaptive.layout.ListDetailPaneScaffold
import androidx.compose.material3.adaptive.layout.calculatePaneScaffoldDirective
import androidx.compose.material3.adaptive.layout.PaneAdaptedValue
import androidx.compose.material3.adaptive.layout.ThreePaneScaffoldValue
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.window.core.layout.WindowSizeClass.Companion.HEIGHT_DP_MEDIUM_LOWER_BOUND
import androidx.window.core.layout.WindowSizeClass.Companion.WIDTH_DP_EXPANDED_LOWER_BOUND
import androidx.window.core.layout.WindowSizeClass.Companion.WIDTH_DP_MEDIUM_LOWER_BOUND

/**
 * Large screens (tablets, unfolded foldables): at least medium width *and* height.
 * Phones keep the single-pane UX in landscape too, where the height is compact.
 */
@Composable
fun isWideLayout(): Boolean {
    val size = currentWindowAdaptiveInfoV2().windowSizeClass
    return size.isWidthAtLeastBreakpoint(WIDTH_DP_MEDIUM_LOWER_BOUND) &&
        size.isHeightAtLeastBreakpoint(HEIGHT_DP_MEDIUM_LOWER_BOUND)
}

/** Expanded width (tablet landscape, desktop): the tab bar moves to a navigation rail. */
@Composable
fun isExpandedLayout(): Boolean {
    val size = currentWindowAdaptiveInfoV2().windowSizeClass
    return size.isWidthAtLeastBreakpoint(WIDTH_DP_EXPANDED_LOWER_BOUND) &&
        size.isHeightAtLeastBreakpoint(HEIGHT_DP_MEDIUM_LOWER_BOUND)
}

/**
 * List-detail for [isWideLayout] windows: [list] on the start side, taking
 * [listFraction] of the width (at most [maxListWidth]), and [detail] filling the
 * rest. Both panes are always shown; the scaffold keeps them clear of a vertical
 * hinge on foldables.
 */
@OptIn(ExperimentalMaterial3AdaptiveApi::class)
@Composable
fun ListDetailPanes(
    list: @Composable () -> Unit,
    detail: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    listFraction: Float = 0.42f,
    maxListWidth: Dp = 400.dp,
) {
    BoxWithConstraints(modifier) {
        // Capped on big tablets so the detail gets the room.
        val listWidth = (maxWidth * listFraction).coerceIn(280.dp, maxListWidth)
        val spacer = 8.dp
        val directive = calculatePaneScaffoldDirective(currentWindowAdaptiveInfoV2()).copy(
            maxHorizontalPartitions = 2,
            horizontalPartitionSpacerSize = spacer,
        )
        ListDetailPaneScaffold(
            directive = directive,
            value = BothPanes,
            listPane = { AnimatedPane(Modifier.preferredWidth(listWidth)) { list() } },
            // The detail takes exactly what's left: if the preferred widths overflow,
            // the scaffold would scale both panes down to an even split instead.
            detailPane = {
                AnimatedPane(Modifier.preferredWidth((maxWidth - listWidth - spacer).coerceAtLeast(0.dp))) { detail() }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3AdaptiveApi::class)
private val BothPanes = ThreePaneScaffoldValue(
    primary = PaneAdaptedValue.Expanded,
    secondary = PaneAdaptedValue.Expanded,
    tertiary = PaneAdaptedValue.Hidden,
)
