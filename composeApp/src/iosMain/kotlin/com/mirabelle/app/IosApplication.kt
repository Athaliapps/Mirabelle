package com.mirabelle.app

import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.network.ktor3.KtorNetworkFetcherFactory
import coil3.request.CachePolicy
import com.mirabelle.app.auth.AuthCredentialStore
import com.mirabelle.app.di.allModules
import com.mirabelle.app.video.IosVideo
import com.mirabelle.app.video.IosVideoDownload
import com.mirabelle.shared.auth.*
import com.mirabelle.shared.di.IosConnection
import com.mirabelle.shared.di.provideHttpClient
import io.ktor.client.HttpClient
import io.ktor.client.engine.darwin.Darwin
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json
import org.koin.core.context.startKoin
import platform.Foundation.NSBundle
import platform.Foundation.NSDate
import platform.Foundation.timeIntervalSince1970

/** Apple APIs only; PKCE validation, rotation and account state stay in HostedSession. */
interface IosNativeServices {
    fun randomToken(): String

    fun sha256Base64Url(value: String): String

    fun authorize(url: String, completion: (String?, String?) -> Unit)

    fun pickImage(camera: Boolean, maxEdge: Int, completion: (ByteArray?, String?) -> Unit)

    fun pickImages(camera: Boolean, maxImages: Int, completion: (List<ByteArray>?, String?) -> Unit)

    fun beginVideoDownload(): IosVideoDownload?

    fun pickVideo(completion: (IosVideo?) -> Unit)

    fun importArchive(completion: (String?, ByteArray?, String?) -> Unit)

    fun exportArchive(name: String, bytes: ByteArray, completion: (String?) -> Unit)
}

object IosApplication {
    private var initialized = false
    lateinit var services: IosNativeServices
        private set

    @Throws(Exception::class)
    fun initialize(services: IosNativeServices) {
        if (initialized) return
        fun setting(key: String): String =
            (NSBundle.mainBundle.objectForInfoDictionaryKey(key) as? String)?.takeIf {
                it.isNotBlank() && !it.contains("$(")
            } ?: error("Missing iOS configuration: $key")
        val environment = setting("MirabelleEnvironment")
        val apiOrigin = setting("MirabelleApiOrigin")
        IosConnection.apiBaseUrl = apiOrigin
        this.services = services
        if (environment in setOf("staging", "production")) {
            val config =
                HostedAuthConfig(
                    environment,
                    setting("MirabelleIdentityOrigin"),
                    apiOrigin,
                    setting("MirabelleOAuthClientId"),
                    setting("MirabelleOAuthRedirectUri"),
                )
            require(config.clientId == "mirabelle-ios-$environment")
            require(config.redirectUri == "com.mirabelle.app.ios.$environment://oauth/callback")
            require(
                !io.ktor.http.Url(apiOrigin).host.let {
                    it == "localhost" || it.endsWith(".local") || it == "127.0.0.1"
                }
            )
            val now = { (NSDate().timeIntervalSince1970 * 1000).toLong() }
            val client =
                HttpClient(Darwin) {
                    expectSuccess = false
                    followRedirects = false
                    engine {
                        configureSession {
                            URLCache = null
                            HTTPShouldSetCookies = false
                        }
                    }
                    install(HttpTimeout) {
                        requestTimeoutMillis = 30_000
                        connectTimeoutMillis = 10_000
                        socketTimeoutMillis = 30_000
                    }
                    install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
                }
            HostedAuthRuntime.initialize(
                HostedSession(
                    config,
                    object : HostedSessionStorage {
                        override fun read() = AuthCredentialStore.readHostedSession()

                        override fun write(record: HostedSessionRecord?) =
                            AuthCredentialStore.writeHostedSession(record)
                    },
                    KtorHostedOAuthApi(client, config, now),
                    now,
                    services::randomToken,
                    services::sha256Base64Url,
                )
            )
        } else {
            require(environment == "development")
            require(apiOrigin.startsWith("http://") || apiOrigin.startsWith("https://"))
        }
        SingletonImageLoader.setSafe {
            ImageLoader.Builder(PlatformContext.INSTANCE)
                .components { add(KtorNetworkFetcherFactory(httpClient = { provideHttpClient() })) }
                .memoryCachePolicy(CachePolicy.DISABLED)
                .diskCachePolicy(CachePolicy.DISABLED)
                .build()
        }
        startKoin { modules(allModules) }
        initialized = true
    }

    fun receiveCallback(url: String) {
        HostedAuthRuntime.callbacks.trySend(url)
    }
}
