package not.really.bevy2.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import not.really.bevy2.AppContainer
import not.really.bevy2.ui.login.LoginScreen
import not.really.bevy2.ui.main.MainScaffold

@Composable
fun AppRoot(container: AppContainer) {
    val session by container.repository.authState.collectAsStateWithLifecycle()

    if (session == null) {
        LoginScreen(container)
    } else {
        MainScaffold(container)
    }
}
