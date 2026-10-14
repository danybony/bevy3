package not.really.bevy2

import android.app.Application
import not.really.bevy2.data.BevyRepository
import not.really.bevy2.data.SessionStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

/** Minimal manual DI container (no Hilt/kapt to keep the build lean). */
class AppContainer(app: Application) {
    private val sessionStore = SessionStore(app)
    val repository = BevyRepository(sessionStore)

    /** SSO token captured from the deep-link redirect, consumed by the login screen. */
    val pendingSsoToken = MutableStateFlow<String?>(null)

    init {
        // Hydrate the in-memory session from disk synchronously at startup so
        // MainActivity can route to login vs. home without a flash.
        runBlocking { repository.bind(sessionStore.session.first()) }
    }
}

class BevyApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
