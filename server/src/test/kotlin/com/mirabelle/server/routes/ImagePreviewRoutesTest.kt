package com.mirabelle.server.routes

import com.mirabelle.server.images.ImageStorage
import com.mirabelle.server.images.UploadedImagePart
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.http.*
import io.ktor.server.routing.*
import io.ktor.server.testing.testApplication
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.io.IOException
import javax.imageio.ImageIO
import kotlin.io.path.createTempDirectory
import kotlin.test.*

class ImagePreviewRoutesTest {
    private val sourceUrl =
        "https://img.thewhiskyexchange.com/1400/obnob.non3.jpg?v=202407241&token=a%2Bb"

    @Test
    fun servesRemoteBytesWithoutCorsHeadersOrPersistingFiles() {
        val bytes =
            ByteArrayOutputStream()
                .also { ImageIO.write(BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB), "jpg", it) }
                .toByteArray()
        withStorage { storage ->
            testApplication {
                application {
                    routing {
                        route("/api/images") {
                            imagePreviewRoute(storage) { url ->
                                assertEquals(sourceUrl, url)
                                // Do not trust the remote content type or require CORS headers.
                                UploadedImagePart(url, "image", "text/html", bytes)
                            }
                        }
                    }
                }
                val response =
                    client.get("/api/images/preview") {
                        url { parameters.append("url", sourceUrl) }
                    }
                assertEquals(HttpStatusCode.OK, response.status)
                assertEquals(ContentType.Image.JPEG, response.contentType())
                assertEquals("no-store", response.headers[HttpHeaders.CacheControl])
                assertEquals("nosniff", response.headers["X-Content-Type-Options"])
                assertContentEquals(bytes, response.body<ByteArray>())
                assertTrue(storage.rootDirectory.listFiles().orEmpty().isEmpty())
            }
        }
    }

    @Test
    fun rejectsMissingUrlsWithoutDownloading() {
        withStorage { storage ->
            testApplication {
                application {
                    routing {
                        route("/api/images") {
                            imagePreviewRoute(storage) { error("Must not download") }
                        }
                    }
                }
                assertEquals(HttpStatusCode.BadRequest, client.get("/api/images/preview").status)
            }
        }
    }

    @Test
    fun refusesPrivateAndNonHttpTargetsUsingTheRealDownloader() {
        withStorage { storage ->
            testApplication {
                application { routing { route("/api/images") { imagePreviewRoute(storage) } } }
                for (target in listOf("http://127.0.0.1/secret", "file:///etc/passwd")) {
                    val response =
                        client.get("/api/images/preview") {
                            url { parameters.append("url", target) }
                        }
                    assertEquals(HttpStatusCode.BadRequest, response.status)
                }
            }
        }
    }

    @Test
    fun rejectsNonImagesAndOversizedResponses() {
        withStorage { storage ->
            testApplication {
                application {
                    routing {
                        route("/api/images") {
                            imagePreviewRoute(storage) { url ->
                                val bytes =
                                    if (url == "large") ByteArray(1025)
                                    else "<html>not an image</html>".encodeToByteArray()
                                UploadedImagePart(url, "image.jpg", "image/jpeg", bytes)
                            }
                        }
                    }
                }
                for (target in listOf("html", "large")) {
                    assertEquals(
                        HttpStatusCode.BadRequest,
                        client.get("/api/images/preview?url=$target").status,
                    )
                }
            }
        }
    }

    @Test
    fun returnsBadGatewayForRemoteDownloadFailures() {
        withStorage { storage ->
            testApplication {
                application {
                    routing {
                        route("/api/images") {
                            imagePreviewRoute(storage) { throw IOException("upstream failed") }
                        }
                    }
                }
                assertEquals(
                    HttpStatusCode.BadGateway,
                    client.get("/api/images/preview?url=unavailable").status,
                )
            }
        }
    }

    private fun withStorage(block: (ImageStorage) -> Unit) {
        val root = createTempDirectory("mirabelle-preview-test-").toFile()
        try {
            block(ImageStorage(root = root, maxBytes = 1024))
        } finally {
            root.deleteRecursively()
        }
    }
}
