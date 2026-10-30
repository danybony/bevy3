package not.really.bevy2.ui.common

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.EventBusy
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import android.content.res.Resources
import androidx.annotation.StringRes
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import not.really.bevy2.AppContainer
import not.really.bevy2.R
import not.really.bevy2.data.UserFacingException
import java.io.IOException
import java.text.DateFormatSymbols
import java.util.Locale
import not.really.bevy2.BevyApp
import not.really.bevy2.ui.theme.ExpressiveShapes

/** Generic async UI state. */
sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: UiText) : UiState<Nothing>
}

@Composable
fun appContainer(): AppContainer {
    val ctx = LocalContext.current
    return (ctx.applicationContext as BevyApp).container
}

/** Centered M3 Expressive loading indicator (morphing shapes in a container). */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun FullScreenLoading(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        ContainedLoadingIndicator(Modifier.size(64.dp))
    }
}

/** An icon sitting in a filled expressive shape (cookie by default). */
@Composable
fun ShapedIcon(
    icon: ImageVector,
    container: Color,
    content: Color,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    shape: Shape = ExpressiveShapes.Cookie,
) {
    Box(
        modifier
            .size(size)
            .clip(shape)
            .background(container),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(size * 0.48f))
    }
}

/** Initials in a cookie shape — used as an avatar fallback. */
@Composable
fun InitialsAvatar(
    name: String,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    container: Color = MaterialTheme.colorScheme.secondaryContainer,
    content: Color = MaterialTheme.colorScheme.onSecondaryContainer,
    shape: Shape = ExpressiveShapes.Cookie,
) {
    val initials = name.split(' ', '.', '@')
        .filter { it.isNotBlank() }
        .take(2)
        .joinToString("") { it.first().uppercase() }
        .ifBlank { "?" }
    Box(
        modifier
            .size(size)
            .clip(shape)
            .background(container),
        contentAlignment = Alignment.Center,
    ) {
        Text(initials, style = MaterialTheme.typography.titleSmall, color = content)
    }
}

/** Chapter logo in a cookie shape; initials while it loads or if there is none. */
@Composable
fun ChapterLogo(name: String, logoUrl: String?, size: Dp, modifier: Modifier = Modifier) {
    Box(modifier, contentAlignment = Alignment.Center) {
        InitialsAvatar(
            name,
            size = size,
            container = MaterialTheme.colorScheme.primaryContainer,
            content = MaterialTheme.colorScheme.onPrimaryContainer,
        )
        if (logoUrl != null) {
            AsyncImage(
                model = logoUrl,
                contentDescription = stringResource(R.string.chapter_logo_description, name),
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(size).clip(ExpressiveShapes.Cookie),
            )
        }
    }
}

@Composable
fun FullScreenError(message: UiText, onRetry: (() -> Unit)? = null, modifier: Modifier = Modifier) {
    MessageState(
        icon = Icons.Outlined.CloudOff,
        title = stringResource(R.string.error_load_title),
        message = message.asString(),
        actionLabel = stringResource(R.string.action_retry).takeIf { onRetry != null },
        onAction = onRetry,
        container = MaterialTheme.colorScheme.errorContainer,
        content = MaterialTheme.colorScheme.onErrorContainer,
        modifier = modifier,
    )
}

@Composable
fun EmptyState(
    title: String,
    message: String? = null,
    icon: ImageVector = Icons.Outlined.EventBusy,
    modifier: Modifier = Modifier,
) {
    MessageState(
        icon = icon,
        title = title,
        message = message,
        container = MaterialTheme.colorScheme.tertiaryContainer,
        content = MaterialTheme.colorScheme.onTertiaryContainer,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun MessageState(
    icon: ImageVector,
    title: String,
    message: String?,
    container: Color,
    content: Color,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(32.dp),
        ) {
            ShapedIcon(icon, container = container, content = content, size = 96.dp)
            Text(title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
            if (message != null) {
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
            if (actionLabel != null && onAction != null) {
                Button(onClick = onAction, shapes = ButtonDefaults.shapes(), modifier = Modifier.padding(top = 4.dp)) {
                    Text(actionLabel)
                }
            }
        }
    }
}

/** Day/month block in a cookie shape. */
@Composable
fun DateBadge(date: EventDate?, modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(56.dp)
            .clip(ExpressiveShapes.Cookie)
            .background(MaterialTheme.colorScheme.secondaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                date?.day ?: "–",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
            Text(
                date?.month?.uppercase() ?: "",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
        }
    }
}

/**
 * Progress styling: live check-ins (upcoming / current events) get a moving
 * wave that fills and counts up; past events are flat and still.
 */
object ProgressWave {
    /** Wave at any partial progress (the M3 default flattens it below 10%). */
    val Live: (Float) -> Float = { p -> if (p > 0.01f && p < 0.99f) 1f else 0f }

    /** No wave: a plain, static bar for historical data. */
    val Static: (Float) -> Float = { 0f }
}

/** [target] that starts from 0 the first time it is shown, then springs to new values. */
@Composable
fun animateFillFromZero(target: Float): Float {
    var shown by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    val value by animateFloatAsState(
        targetValue = if (shown) target else 0f,
        animationSpec = MaterialTheme.motionScheme.slowSpatialSpec(),
        label = "fill",
    )
    return value.coerceIn(0f, 1f)
}

/** Count that ticks up from 0 the first time it is shown, then to new values. */
@Composable
fun animateCountFromZero(target: Int): Int {
    var shown by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    val value by animateIntAsState(
        targetValue = if (shown) target else 0,
        animationSpec = tween(durationMillis = 900, easing = FastOutSlowInEasing),
        label = "count",
    )
    return value
}

/**
 * Text shown to the user: a string resource (translated when it's displayed, so it
 * follows the device language) or text as the server sent it.
 */
sealed interface UiText {
    data class Res(@StringRes val id: Int, val args: List<Any> = emptyList()) : UiText
    data class Raw(val text: String) : UiText

    /** Resolves outside composition, e.g. for a snackbar. Args that are [UiText] resolve too. */
    fun asString(resources: Resources): String = when (this) {
        is Raw -> text
        is Res -> resources.getString(id, *args.map { (it as? UiText)?.asString(resources) ?: it }.toTypedArray())
    }
}

fun uiText(@StringRes id: Int, vararg args: Any): UiText = UiText.Res(id, args.toList())

@Composable
fun UiText.asString(): String = asString(LocalResources.current)

/** An error for the UI: our own messages translated, the server's verbatim, network trouble explained. */
fun Throwable.toUiText(): UiText = when {
    this is UserFacingException -> UiText.Res(messageRes, args.toList())
    this is IOException -> uiText(R.string.error_network)
    !message.isNullOrBlank() -> UiText.Raw(message!!)
    else -> uiText(R.string.error_generic)
}

/** Translated label for one of Bevy's event statuses ("Live", "Published" …); unknown ones as sent. */
@Composable
fun eventStatusLabel(status: String): String = when (status.lowercase()) {
    "live" -> stringResource(R.string.event_status_live)
    "published" -> stringResource(R.string.event_status_published)
    "pending" -> stringResource(R.string.event_status_pending)
    "draft" -> stringResource(R.string.event_status_draft)
    "completed" -> stringResource(R.string.event_status_completed)
    "canceled", "cancelled" -> stringResource(R.string.event_status_canceled)
    else -> status
}

/** Parsed pieces of a Bevy ISO date ("2027-08-31T00:00:51+01:00"), no java.time (minSdk 24). */
data class EventDate(val day: String, val month: String, val year: String, val time: String?) {
    val short: String get() = "$day $month $year"

    companion object {
        /** Short month names in the device language ("Oct", "ott" …). */
        private fun shortMonth(index: Int): String? =
            DateFormatSymbols.getInstance(Locale.getDefault()).shortMonths.getOrNull(index)
                ?.trimEnd('.')
                ?.replaceFirstChar { it.titlecase(Locale.getDefault()) }

        fun parse(iso: String?): EventDate? {
            if (iso == null || iso.length < 10) return null
            val month = iso.substring(5, 7).toIntOrNull()?.let { shortMonth(it - 1) } ?: return null
            val day = iso.substring(8, 10).trimStart('0')
            val time = if (iso.length >= 16 && iso[10] == 'T') iso.substring(11, 16) else null
            return EventDate(day = day, month = month, year = iso.substring(0, 4), time = time)
        }
    }
}
