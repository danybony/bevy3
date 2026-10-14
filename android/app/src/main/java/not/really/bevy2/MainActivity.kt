package not.really.bevy2

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import not.really.bevy2.ui.AppRoot
import not.really.bevy2.ui.theme.BevyOrganizerTheme

class MainActivity : ComponentActivity() {

    private val container get() = (application as BevyApp).container

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        captureSsoToken(intent)

        setContent {
            BevyOrganizerTheme {
                AppRoot(container)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        captureSsoToken(intent)
    }

    /** Pulls the token out of a {scheme}://token/<token> SSO redirect. */
    private fun captureSsoToken(intent: Intent?) {
        val data = intent?.data ?: return
        if (data.host != "token") return
        val token = data.lastPathSegment?.takeIf { it.isNotBlank() }
            ?: data.getQueryParameter("token")
        if (!token.isNullOrBlank()) {
            container.pendingSsoToken.value = token
        }
    }
}
