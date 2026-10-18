package com.mirabelle.server

import com.mirabelle.server.ai.WineAiEnrichmentService
import com.mirabelle.server.archive.ArchiveService
import com.mirabelle.server.auth.AuthService
import com.mirabelle.server.auth.EXTERNAL_JWT_PROVIDER
import com.mirabelle.server.auth.ExternalJwtAuthenticator
import com.mirabelle.server.auth.ServerAuthMode
import com.mirabelle.server.auth.configureExternalJwtAuthentication
import com.mirabelle.server.db.DatabaseFactory
import com.mirabelle.server.db.dao.CocktailDao
import com.mirabelle.server.db.dao.CookingSessionDao
import com.mirabelle.server.db.dao.DinnerDao
import com.mirabelle.server.db.dao.DrinkDao
import com.mirabelle.server.db.dao.ImageDao
import com.mirabelle.server.db.dao.IngredientDao
import com.mirabelle.server.db.dao.RecipeDao
import com.mirabelle.server.db.dao.RecipeImportSettingsDao
import com.mirabelle.server.db.dao.ShoppingDao
import com.mirabelle.server.db.dao.UserSettingsDao
import com.mirabelle.server.db.dao.WineDao
import com.mirabelle.server.images.ImageStorage
import com.mirabelle.server.plugins.*
import com.mirabelle.server.routes.archiveRoutes
import com.mirabelle.server.routes.authRoutes
import com.mirabelle.server.routes.cocktailRoutes
import com.mirabelle.server.routes.cookingSessionRoutes
import com.mirabelle.server.routes.dinnerRoutes
import com.mirabelle.server.routes.drinkRoutes
import com.mirabelle.server.routes.externalAuthRoutes
import com.mirabelle.server.routes.healthRoutes
import com.mirabelle.server.routes.imageRoutes
import com.mirabelle.server.routes.ingredientRoutes
import com.mirabelle.server.routes.recipeImageRoutes
import com.mirabelle.server.routes.recipeImportSettingsRoutes
import com.mirabelle.server.routes.recipeRoutes
import com.mirabelle.server.routes.shoppingRoutes
import com.mirabelle.server.routes.userSettingsRoutes
import com.mirabelle.server.routes.wineRoutes
import com.mirabelle.server.video.videoImportRoutes
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.*
import io.ktor.server.application.ApplicationCallPipeline
import io.ktor.server.auth.authenticate
import io.ktor.server.engine.*
import io.ktor.server.http.content.staticFiles
import io.ktor.server.netty.*
import io.ktor.server.response.respond
import io.ktor.server.response.respondFile
import io.ktor.server.routing.*
import java.io.File
import org.koin.ktor.ext.get

fun main() {
    val port = System.getenv("PORT")?.toIntOrNull() ?: 8081
    embeddedServer(Netty, port = port, module = Application::module).start(wait = true)
}

fun Application.module() {
    configureKoin()
    configureObservability()
    configureSerialization()
    configureCors()
    configureStatusPages()
    DatabaseFactory.init()
    val recipeDao: RecipeDao = get()
    val imageStorage: ImageStorage = get()
    val imageDao: ImageDao = get()
    val recipeImageSearch: com.mirabelle.server.images.RecipeImageSearchService = get()
    val ingredientDao: IngredientDao = get()
    val recipeImportSettingsDao: RecipeImportSettingsDao = get()
    val wineDao: WineDao = get()
    val drinkDao: DrinkDao = get()
    val cocktailDao: CocktailDao = get()
    val shoppingDao: ShoppingDao = get()
    val dinnerDao: DinnerDao = get()
    val cookingSessionDao: CookingSessionDao = get()
    val wineEnrichmentService: WineAiEnrichmentService = get()
    val archiveService: ArchiveService = get()
    val authService: AuthService = get()
    val externalJwtAuthenticator: ExternalJwtAuthenticator = get()
    val userSettingsDao: UserSettingsDao = get()
    if (authService.config.mode == ServerAuthMode.ExternalJwt) {
        configureExternalJwtAuthentication(externalJwtAuthenticator)
    }

    val videoRemote =
        authService.config.remoteAiGateway?.let {
            com.mirabelle.server.ai.RemoteAiGatewayClient(
                get(),
                it,
                requireNotNull(authService.config.externalJwt),
            )
        }
    val videoToken =
        com.mirabelle.server.config.ServerConfig.optional("MIRABELLE_VIDEO_WORKER_TOKEN")
    val videoUrl = com.mirabelle.server.config.ServerConfig.optional("MIRABELLE_VIDEO_WORKER_URL")
    val videoService =
        com.mirabelle.server.video.VideoImportService(
            if (videoUrl != null && videoToken != null)
                com.mirabelle.server.video.WorkerVideoSourceProvider(get(), videoUrl, videoToken)
            else null,
            wineEnrichmentService,
            videoRemote,
            this,
            com.mirabelle.server.config.ServerConfig.value(
                    "MIRABELLE_VIDEO_IMPORT_ENABLED",
                    "false",
                )
                .toBoolean(),
        )

    fun Route.protectedApplicationRoutes() {
        videoImportRoutes(videoService, authService)
        userSettingsRoutes(authService, userSettingsDao)
        archiveRoutes(archiveService)
        imageRoutes(imageDao, imageStorage)
        recipeImageRoutes(recipeImageSearch)
        ingredientRoutes(ingredientDao)
        recipeImportSettingsRoutes(recipeImportSettingsDao)
        recipeRoutes(
            recipeDao,
            dinnerDao,
            cookingSessionDao,
            recipeImportSettingsDao,
            wineEnrichmentService,
            recipeImageSearch,
        )
        wineRoutes(wineDao, dinnerDao, wineEnrichmentService)
        drinkRoutes(drinkDao, dinnerDao, wineEnrichmentService)
        cocktailRoutes(cocktailDao, recipeImportSettingsDao)
        shoppingRoutes(shoppingDao)
        dinnerRoutes(dinnerDao, cookingSessionDao)
        cookingSessionRoutes(cookingSessionDao)
        webRoutes(imageStorage)
    }

    routing {
        healthRoutes(imageStorage, authService, wineEnrichmentService)
        if (authService.config.mode == ServerAuthMode.ExternalJwt) {
            externalAuthRoutes(authService)
            authenticate(EXTERNAL_JWT_PROVIDER) { protectedApplicationRoutes() }
        } else {
            authRoutes(authService)
            route("") {
                intercept(ApplicationCallPipeline.Plugins) {
                    if (authService.isPublic(call)) return@intercept
                    if (authService.authenticate(call) == null) {
                        authService.respondUnauthenticated(call)
                        finish()
                    }
                }
                protectedApplicationRoutes()
            }
        }
    }
}

private fun Route.webRoutes(imageStorage: ImageStorage) {
    val webRoot = System.getenv("MIRABELLE_WEB_ROOT")?.let(::File) ?: File("static")
    val imageRoot = imageStorage.rootDirectory

    imageStorage.ensureWritable()
    head("/media/images/{fileName}") {
        val fileName =
            call.parameters["fileName"]?.takeIf {
                it.endsWith(".webp") && '/' !in it && '\\' !in it
            } ?: return@head call.respond(HttpStatusCode.NotFound)
        val image = imageRoot.resolve(fileName)
        if (!image.isFile) {
            return@head call.respond(HttpStatusCode.NotFound)
        }
        call.respondFile(image)
    }
    staticFiles("/media/images", imageRoot)

    if (!webRoot.isDirectory) {
        return
    }

    staticFiles("/", webRoot, index = "index.html") {
        fallback { requestedPath, call ->
            val index = webRoot.resolve("index.html")
            if (
                requestedPath.startsWith("api/") ||
                    requestedPath == "health" ||
                    requestedPath == "ready" ||
                    !index.isFile
            ) {
                call.respond(HttpStatusCode.NotFound)
            } else {
                call.respondFile(index)
            }
        }
    }
}
