package not.really.bevy2.data.net

import com.jakewharton.retrofit2.converter.kotlinx.serialization.asConverterFactory
import kotlinx.serialization.json.Json
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit

/**
 * Builds Retrofit services. The Bevy API version header and the `Token`
 * authorization are added here, matching the legacy app exactly:
 *   Accept: application/json; version=bevy.1.0
 *   Authorization: Token <token>
 */
object ApiFactory {

    val json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
        coerceInputValues = true
    }

    private val jsonMediaType = "application/json".toMediaType()

    const val VERSION_ACCEPT = "application/json; version=bevy.1.0"

    private fun baseClient(tokenProvider: () -> String?): OkHttpClient {
        val headers = Interceptor { chain ->
            val builder = chain.request().newBuilder()
                .header("Accept", VERSION_ACCEPT)
            tokenProvider()?.let { builder.header("Authorization", "Token $it") }
            chain.proceed(builder.build())
        }
        val logging = HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BASIC
        }
        return OkHttpClient.Builder()
            .addInterceptor(headers)
            .addInterceptor(logging)
            .build()
    }

    fun discoveryApi(discoveryBaseUrl: String): DiscoveryApi =
        Retrofit.Builder()
            .baseUrl(discoveryBaseUrl)
            .client(baseClient { null })
            .addConverterFactory(json.asConverterFactory(jsonMediaType))
            .build()
            .create(DiscoveryApi::class.java)

    /** [apiRoot] must end with `/` (the discovery `api_root` already does). */
    fun bevyApi(apiRoot: String, tokenProvider: () -> String?): BevyApi =
        Retrofit.Builder()
            .baseUrl(apiRoot)
            .client(baseClient(tokenProvider))
            .addConverterFactory(json.asConverterFactory(jsonMediaType))
            .build()
            .create(BevyApi::class.java)

    /** Plain client (no Bevy headers) for public pages. */
    val plainClient: OkHttpClient by lazy { OkHttpClient() }

    /** Algolia search for [appId]; no Bevy headers (auth is the secured key per request). */
    fun algoliaApi(appId: String): AlgoliaApi =
        Retrofit.Builder()
            .baseUrl("https://${appId.lowercase()}-dsn.algolia.net/")
            .client(
                OkHttpClient.Builder()
                    .addInterceptor(HttpLoggingInterceptor().apply { level = HttpLoggingInterceptor.Level.BASIC })
                    .build(),
            )
            .addConverterFactory(json.asConverterFactory(jsonMediaType))
            .build()
            .create(AlgoliaApi::class.java)
}
