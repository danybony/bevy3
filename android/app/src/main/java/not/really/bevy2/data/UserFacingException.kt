package not.really.bevy2.data

import androidx.annotation.StringRes

/**
 * A failure explained by a string resource, so the UI shows it in the user's
 * language. [args] fill the resource's placeholders (often the HTTP status and
 * the server's detail, which stay as Bevy sent them).
 */
class UserFacingException(
    @StringRes val messageRes: Int,
    vararg val args: Any,
    cause: Throwable? = null,
) : RuntimeException(null, cause)
