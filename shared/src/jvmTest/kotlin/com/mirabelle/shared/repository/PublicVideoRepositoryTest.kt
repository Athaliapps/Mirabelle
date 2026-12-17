package com.mirabelle.shared.repository

import io.ktor.client.*
import io.ktor.client.engine.mock.*
import io.ktor.client.plugins.cookies.*
import io.ktor.http.*
import kotlin.test.*
import kotlinx.coroutines.*
import kotlinx.serialization.json.*

class PublicVideoRepositoryTest {
    private val ig = "https://www.instagram.com/reel/Cook_123/"
    private val tt = "https://www.tiktok.com/@kitchen/video/1234567890"
    private val media = "https://video.cdninstagram.com/movie.mp4?token=a%2Bb&n=5"
    private val mp4 = headersOf(HttpHeaders.ContentType, "video/mp4")
    private val page = headersOf(HttpHeaders.ContentType, "text/html; charset=utf-8")

    private fun repository(handler: MockRequestHandler) = KtorPublicVideoRepository {
        HttpClient(MockEngine(handler)) {
            followRedirects = false
            install(HttpCookies)
        }
    }

    private fun instagram(seconds: Int = 20, blocked: Boolean = false): String {
        val content =
            """{"context":{"shortcode":"Cook_123","copyright_blocked":$blocked},"gql_data":{"shortcode_media":{"shortcode":"Cook_123","is_video":true,"video_url":"$media","video_duration":$seconds,"edge_media_to_caption":{"edges":[{"node":{"text":"Mix 200 g flour with water."}}]}}}}"""
        return """<script>{"contextJSON":""" + JsonPrimitive(content) + "}</script>"
    }

    @Test
    fun signedReelMediaStaysLocalAndTrackingIsRemoved() = runBlocking {
        val bytes = mutableListOf<Byte>()
        val subject = repository { req ->
            assertNull(req.headers[HttpHeaders.Authorization])
            when (req.url.toString()) {
                ig + "embed/captioned/" -> respond(instagram(), headers = page)
                media -> respond(byteArrayOf(1, 2, 3), headers = mp4)
                else -> error("Unapproved URL")
            }
        }
        val result =
            subject.read(ig + "?igsh=private", "fr") { download ->
                download { b, n -> bytes.addAll(b.take(n)) }
            }
        assertEquals(ig, result.url)
        assertEquals("Mix 200 g flour with water.", result.description)
        assertEquals(listOf<Byte>(1, 2, 3), bytes)
    }

    @Test
    fun shortTikTokLinksKeepOnlyPerImportGuestCookies() = runBlocking {
        val subject = repository { req ->
            when (req.url.host) {
                "vm.tiktok.com" ->
                    respond(
                        "",
                        HttpStatusCode.Found,
                        headersOf(HttpHeaders.Location, tt + "?tracking=123"),
                    )
                "www.tiktok.com" -> {
                    assertNull(req.headers[HttpHeaders.Cookie])
                    respond(
                        """<script id="__UNIVERSAL_DATA_FOR_REHYDRATION__" type="application/json">{"__DEFAULT_SCOPE__":{"webapp.video-detail":{"statusCode":0,"itemInfo":{"itemStruct":{"id":"1234567890","desc":"Mix one egg with milk.","video":{"duration":20,"downloadAddr":"https://v16.tiktok.com/data"}}}}}}</script>""",
                        headers =
                            headersOf(
                                HttpHeaders.ContentType to listOf("text/html"),
                                HttpHeaders.SetCookie to
                                    listOf("guest=1; Domain=tiktok.com; Path=/; Secure"),
                            ),
                    )
                }
                "v16.tiktok.com" -> {
                    assertEquals("guest=1", req.headers[HttpHeaders.Cookie])
                    respond(byteArrayOf(1), headers = mp4)
                }
                else -> error("Unsafe host")
            }
        }
        repeat(2) {
            var received = 0
            val result =
                subject.read("https://vm.tiktok.com/abCD/", "en") { write ->
                    write { _, n -> received += n }
                }
            assertEquals(1, received)
            assertEquals(tt, result.url)
        }
    }

    @Test
    fun shortsUseMatchingDescriptionAndTimedCaptions() = runBlocking {
        val subject = repository { req ->
            when (req.url.encodedPath) {
                "/watch" ->
                    respond(
                        """<script>var ytInitialPlayerResponse = {"playabilityStatus":{"status":"OK"},"videoDetails":{"videoId":"abcdefghijk","lengthSeconds":"21","shortDescription":"Stir {flour} with \"milk\" and 1 egg."},"captions":{"playerCaptionsTracklistRenderer":{"captionTracks":[{"languageCode":"fr","baseUrl":"https://www.youtube.com/api/timedtext?v=abcdefghijk"}]}}};</script>""",
                        headers = page,
                    )
                "/api/timedtext" ->
                    respond(
                        """<transcript><text start="1.25">Mix &amp; cook.</text></transcript>"""
                    )
                else -> error("Unexpected URL")
            }
        }
        val result =
            subject.read("https://youtube.com/shorts/abcdefghijk?si=test", "fr") {
                error("Unexpected video")
            }
        assertEquals("Stir {flour} with \"milk\" and 1 egg.", result.description)
        assertEquals("Mix & cook.", result.segments.single().text)
        assertEquals(1250L, result.segments.single().offsetMs)
    }

    @Test
    fun rejectsPrivateOrUnrelatedDestinationsAndEnforcesLimits() = runBlocking {
        val subject = repository { error("Unexpected request") }
        for (link in
            listOf(
                "http://www.instagram.com/reel/Cook_123/",
                "https://www.youtube.com.evil.example/watch?v=abcdefghijk",
                "https://127.0.0.1/",
                "https://person@instagram.com/reel/ABC/",
                "https://youtube.com/watch?v=abcdefghijk&list=1",
            )) {
            assertFailsWith<VideoImportException> { subject.read(link, "en") {} }
        }
        for (blocked in listOf(true, false)) {
            val reader = repository { respond(instagram(1201, blocked), headers = page) }
            val failure =
                assertFailsWith<VideoImportException> {
                    reader.read(ig, "en") { error("No media") }
                }
            assertEquals(if (blocked) "video_unavailable" else "video_too_long", failure.code)
        }
    }

    @Test
    fun neverFollowsOffSiteRedirectOrUsesSignInHtmlAsVideo() = runBlocking {
        for (redirect in listOf(false, true)) {
            val reader = repository { req ->
                when (req.url.host) {
                    "www.instagram.com" -> respond(instagram(), headers = page)
                    "video.cdninstagram.com" ->
                        if (redirect)
                            respond(
                                "",
                                HttpStatusCode.Found,
                                headersOf(HttpHeaders.Location, "https://localhost/"),
                            )
                        else respond("Login", headers = page)
                    else -> error("Offsite redirect")
                }
            }
            var written = 0
            val result = reader.read(ig, "en") { write -> write { _, n -> written += n } }
            assertEquals(0, written)
            assertEquals("Mix 200 g flour with water.", result.description)
        }
    }

    @Test
    fun cancellationIsNeverReplacedWithACaptionFallback() = runBlocking {
        val reader = repository { respond(instagram(), headers = page) }
        assertFailsWith<CancellationException> {
            reader.read(ig, "en") { throw CancellationException() }
        }
        Unit
    }

    @Test
    fun shortRedirectCannotSelectADifferentSiteOrPost() = runBlocking {
        for (target in listOf(tt, "https://www.instagram.com/reel/Other/", "http://127.0.0.1/")) {
            var requests = 0
            val subject = repository { req ->
                requests++
                when (req.url.toString()) {
                    ig + "embed/captioned/" -> respond("", HttpStatusCode.NotFound)
                    ig -> respond("", HttpStatusCode.Found, headersOf(HttpHeaders.Location, target))
                    else -> error("Followed a different destination")
                }
            }
            assertFailsWith<VideoImportException> { subject.read(ig, "en") {} }
            assertEquals(2, requests)
        }
    }

    @Test
    fun partialOrOversizedResponsesNeverProduceAShortVideo() = runBlocking {
        for (size in listOf(4L, 100_000_001L)) {
            val subject = repository { req ->
                if (req.url.toString() == media)
                    respond(
                        byteArrayOf(1, 2),
                        HttpStatusCode.PartialContent,
                        headersOf(
                            HttpHeaders.ContentType to listOf("video/mp4"),
                            HttpHeaders.ContentRange to
                                listOf("bytes 0-" + (if (size == 4L) 1 else size - 1) + "/$size"),
                        ),
                    )
                else respond(instagram(), headers = page)
            }
            var written = 0
            val store: suspend (VideoDownload) -> Unit = { write -> write { _, n -> written += n } }
            if (size == 4L) {
                val result = subject.read(ig, "en", store)
                assertEquals("Mix 200 g flour with water.", result.description)
            } else {
                val e = assertFailsWith<VideoImportException> { subject.read(ig, "en", store) }
                assertEquals("source_too_large", e.code)
            }
            assertEquals(0, written)
        }
    }

    @Test
    fun mobileTikTokRespectsDownloadSettingsAndRejectsAnEmptyCaption() = runBlocking {
        val subject = repository { req ->
            assertEquals(tt, req.url.toString())
            respond(
                """<script id="__UNIVERSAL_DATA_FOR_REHYDRATION__">{"__DEFAULT_SCOPE__":{"webapp.reflow.video.detail":{"itemInfo":{"itemStruct":{"id":"1234567890","desc":"#dinner","item_control":{"can_download":false},"video":{"duration":20,"downloadAddr":"https://v16.tiktok.com/movie"}}}}}}</script>""",
                headers = page,
            )
        }
        val e =
            assertFailsWith<VideoImportException> {
                subject.read(tt, "en") { error("Download disabled") }
            }
        assertEquals("video_unavailable", e.code)
    }

    @Test
    fun youtubeUsesOnlyCaptionTracksForTheSameVideo() = runBlocking {
        val subject = repository { req ->
            assertEquals("/watch", req.url.encodedPath)
            respond(
                """var ytInitialPlayerResponse={"playabilityStatus":{"status":"OK"},"videoDetails":{"videoId":"abcdefghijk","lengthSeconds":"21","shortDescription":"Mix 1 egg with the flour."},"captions":{"playerCaptionsTracklistRenderer":{"captionTracks":[{"baseUrl":"https://www.youtube.com/api/timedtext?v=different"}]}}};""",
                headers = page,
            )
        }
        val result =
            subject.read("https://youtu.be/abcdefghijk", "en") { error("Unexpected movie") }
        assertEquals("Mix 1 egg with the flour.", result.description)
        assertTrue(result.segments.isEmpty())
        assertNull(result.seconds)
    }

    @Test
    fun usesSecondTrackAndFallsBackToPublicTranscriptWhenFilesAreEmpty() = runBlocking {
        val captions = "https://www.youtube.com/api/timedtext?v=abcdefghijk"
        val transcript = """{"events":[{"tStartMs":1000,"segs":[{"utf8":"Whisk two eggs."}]}]}"""
        for (empty in listOf(true, false)) {
            var panels = 0
            val subject =
                KtorPublicVideoRepository({ id ->
                    assertEquals("abcdefghijk", id)
                    panels++
                    transcript
                }) {
                    HttpClient(
                        MockEngine { req ->
                            when (req.url.encodedPath) {
                                "/watch" ->
                                    respond(
                                        """var ytInitialPlayerResponse={"playabilityStatus":{"status":"OK"},"videoDetails":{"videoId":"abcdefghijk","lengthSeconds":"20"},"captions":{"playerCaptionsTracklistRenderer":{"captionTracks":[{"baseUrl":"$captions&lang=en","languageCode":"en"},{"baseUrl":"$captions&lang=fr","languageCode":"fr"}]}}};""",
                                        headers = page,
                                    )
                                "/api/timedtext" -> {
                                    assertEquals(
                                        "https://www.youtube.com/watch?v=abcdefghijk",
                                        req.headers["Referer"],
                                    )
                                    respond(
                                        if (empty || req.url.parameters["lang"] == "en") ""
                                        else transcript
                                    )
                                }
                                else -> error("Unexpected site")
                            }
                        }
                    ) {
                        followRedirects = false
                    }
                }
            val result = subject.read("https://youtu.be/abcdefghijk", "en") { error("No media") }
            assertEquals("Whisk two eggs.", result.segments.single().text)
            assertEquals(1000L, result.segments.single().offsetMs)
            assertEquals(if (empty) 1 else 0, panels)
        }
    }

    @Test
    fun dropsStandaloneSpeechWeightsButPreservesVisualAmountsAndNarration() {
        val weight = com.mirabelle.shared.dto.VideoTranscriptSegmentDto("1.5kgs", 0L)
        val label = weight.copy(kind = "visual")
        val speech = weight.copy(text = "Mix the potatoes with oil")
        assertEquals(listOf(label), listOf(weight, label).withoutIsolatedMeasurements())
        assertEquals(listOf(weight, speech), listOf(weight, speech).withoutIsolatedMeasurements())
    }

    @Test
    fun readsTimedTextAndJsonWithoutInventingTimestamps() {
        val xml =
            publicCaptions(
                """<p t="500"><s>Mix &#38; </s><s>cook.</s></p><p t="1100">Too late</p>""",
                1.0,
            )
        val json =
            publicCaptions(
                """{"events":[{"tStartMs":500,"segs":[{"utf8":"Mix & "},{"utf8":"cook."}]},{"segs":[{"utf8":"No time"}]}]}""",
                1.0,
            )
        assertEquals("Mix & cook.", xml.single().text)
        assertEquals(500L, xml.single().offsetMs)
        assertEquals(xml, json)
    }

    @Test
    fun redirectedInstagramPostKeepsOnlyTheCanonicalLink() = runBlocking {
        val subject = repository { req ->
            when (req.url.encodedPath) {
                "/share/reel/shareId/" ->
                    respond(
                        "",
                        HttpStatusCode.Found,
                        headersOf(HttpHeaders.Location, "/chef/p/Cook_123/?tracking=x"),
                    )
                "/p/Cook_123/embed/captioned/" -> respond(instagram(), headers = page)
                "/movie.mp4" -> respond(byteArrayOf(1), headers = mp4)
                else -> error("Unrecognized page")
            }
        }
        val result =
            subject.read("https://www.instagram.com/share/reel/shareId/", "en") { write ->
                write { _, _ -> }
            }
        assertEquals("https://www.instagram.com/p/Cook_123/", result.url)
    }

    @Test
    fun instagramDescriptionMustMatchTheSharedPost() {
        val html =
            """<meta property="og:url" content="$ig"><meta property="og:description" content="User: &quot;Mix 1 egg &amp; flour.&quot;.">"""
        assertEquals("Mix 1 egg & flour.", instagramDescription(html, "Cook_123").description)
        assertFailsWith<VideoImportException> { instagramDescription(html, "Other") }
        assertFailsWith<VideoImportException> {
            instagramDescription(html.substringAfter('>'), "Cook_123")
        }
    }
}
