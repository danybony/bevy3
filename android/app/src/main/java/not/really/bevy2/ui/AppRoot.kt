package not.really.bevy2.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import not.really.bevy2.AppContainer
import not.really.bevy2.ui.login.LoginScreen
import not.really.bevy2.ui.main.MainScaffold

@Composable
fun AppRoot(container: AppContainer) {
    val session by container.repository.authState.collectAsStateWithLifecycle()

    val chapter by container.repository.activeChapter.collectAsStateWithLifecycle()

    if (session == null) {
        LoginScreen(container)
    } else {
        // A new chapter starts the main UI afresh: new screens and view models, nothing left
        // over from the previous chapter (open event, loaded lists, forms).
        key(chapter?.id) { MainScaffold(container) }
    }
}
