package not.really.bevy2.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Persists the authenticated session. Mirrors what the legacy app kept in
 * expo-secure-store + BEVY_PREFERENCES: the token, the resolved tenant
 * api_root, and the currently selected chapter.
 *
 * NOTE: DataStore is not hardware-backed. For production, wrap the token with
 * androidx.security EncryptedSharedPreferences / Keystore (the legacy app used
 * the iOS/Android secure enclave via SecureStore).
 */
private val Context.dataStore by preferencesDataStore(name = "bevy_session")

data class Session(
    val token: String,
    val apiRoot: String,
    val communityUrl: String,
    val chapterId: Long,
    val chapterTitle: String,
    /** Last known role on the chapter, so the right tabs show at launch. Null until first known. */
    val role: ChapterRole? = null,
)

class SessionStore(private val context: Context) {

    private object Keys {
        val TOKEN = stringPreferencesKey("token")
        val API_ROOT = stringPreferencesKey("api_root")
        val COMMUNITY_URL = stringPreferencesKey("community_url")
        val CHAPTER_ID = longPreferencesKey("chapter_id")
        val CHAPTER_TITLE = stringPreferencesKey("chapter_title")
        val ROLE = stringPreferencesKey("chapter_role")
        /** Domain of the last community used; kept across sign-outs. */
        val LAST_COMMUNITY = stringPreferencesKey("last_community")
    }

    val lastCommunity: Flow<String?> = context.dataStore.data.map { it[Keys.LAST_COMMUNITY] }

    suspend fun saveLastCommunity(domain: String) {
        context.dataStore.edit { p -> p[Keys.LAST_COMMUNITY] = domain }
    }

    val session: Flow<Session?> = context.dataStore.data.map { p ->
        val token = p[Keys.TOKEN] ?: return@map null
        val apiRoot = p[Keys.API_ROOT] ?: return@map null
        Session(
            token = token,
            apiRoot = apiRoot,
            communityUrl = p[Keys.COMMUNITY_URL].orEmpty(),
            chapterId = p[Keys.CHAPTER_ID] ?: -1L,
            chapterTitle = p[Keys.CHAPTER_TITLE].orEmpty(),
            role = ChapterRole.entries.firstOrNull { it.name == p[Keys.ROLE] },
        )
    }

    suspend fun save(session: Session) {
        context.dataStore.edit { p ->
            p[Keys.TOKEN] = session.token
            p[Keys.API_ROOT] = session.apiRoot
            p[Keys.COMMUNITY_URL] = session.communityUrl
            p[Keys.CHAPTER_ID] = session.chapterId
            p[Keys.CHAPTER_TITLE] = session.chapterTitle
            if (session.role != null) p[Keys.ROLE] = session.role.name else p.remove(Keys.ROLE)
        }
    }

    suspend fun updateChapter(chapterId: Long, chapterTitle: String) {
        context.dataStore.edit { p ->
            p[Keys.CHAPTER_ID] = chapterId
            p[Keys.CHAPTER_TITLE] = chapterTitle
            p.remove(Keys.ROLE)
        }
    }

    suspend fun updateRole(role: ChapterRole) {
        context.dataStore.edit { p -> p[Keys.ROLE] = role.name }
    }

    /** Signs out: drops the session but remembers the community for the next sign-in. */
    suspend fun clear() {
        context.dataStore.edit { p ->
            val last = p[Keys.LAST_COMMUNITY]
            p.clear()
            if (last != null) p[Keys.LAST_COMMUNITY] = last
        }
    }
}
