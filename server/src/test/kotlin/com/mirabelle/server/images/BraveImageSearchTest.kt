package com.mirabelle.server.images

import com.mirabelle.shared.dto.*
import java.time.*
import kotlin.io.path.createTempDirectory
import kotlin.test.*
import kotlinx.coroutines.runBlocking
import org.jetbrains.exposed.v1.jdbc.*
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.junit.Before

class BraveImageSearchTest {
    private lateinit var database: Database

    @Before
    fun setup() {
        database =
            Database.connect(
                "jdbc:sqlite:${createTempDirectory().resolve("test.db")}",
                "org.sqlite.JDBC",
            )
        transaction(database) { SchemaUtils.create(ImageSearchMonths, ImageSearchRequests) }
    }

    private val initial = Instant.parse("2026-10-11T12:00:00Z")
    private var now = initial
    private val clock =
        object : Clock() {
            override fun getZone() = ZoneOffset.UTC

            override fun withZone(zone: java.time.ZoneId) = this

            override fun instant() = now
        }
    private var calls = 0

    private fun service(cap: Long = 50_000, fail: Boolean = false) =
        BraveImageSearch(
            database,
            "test-key",
            cap,
            true,
            clock,
            { _, query ->
                calls++
                assertTrue(query.contains("safesearch=strict"))
                assertTrue(query.contains("search_lang=fr"))
                if (fail) error("uncertain provider timeout")
                """{"results":[]}"""
            },
            rowLocks = false,
        )

    private fun input(id: String = "request-0001", query: String = "tarte citron") =
        ImageSearchRequestDto(id, query, "fr")

    @Test
    fun `duplicate requests return cached results without spending twice`() = runBlocking {
        val service = service()
        service.search("tenant-1", input())
        service.search("tenant-1", input())
        assertEquals(1, calls)
        assertEquals(5_000L, service.status().usedMicros)
        assertEquals(
            "request_conflict",
            assertFailsWith<ImageSearchFailure> {
                    service.search("tenant-1", input(query = "different"))
                }
                .code,
        )
        assertEquals(
            "request_already_used",
            assertFailsWith<ImageSearchFailure> { service().search("tenant-1", input()) }.code,
        )
    }

    @Test
    fun `uncertain failures consume budget and cannot be retried with same id`() = runBlocking {
        val service = service(cap = 5_000, fail = true)
        assertFailsWith<ImageSearchFailure> { service.search("tenant-1", input()) }
        assertEquals(5_000L, service.status().usedMicros)
        assertEquals(1L, service.status().failures)
        assertEquals(
            "budget_exhausted",
            assertFailsWith<ImageSearchFailure> {
                    service.search("tenant-2", input("request-0002"))
                }
                .code,
        )
        assertEquals(1, calls)
    }

    @Test
    fun `budget resets by UTC month but request ids stay deduplicated`() = runBlocking {
        val service = service(cap = 5_000)
        service.search("tenant-1", input())
        now = Instant.parse("2026-11-01T00:00:00Z")
        assertEquals(0L, service.status().usedMicros)
        service.search("tenant-1", input("request-0002"))
        assertEquals(5_000L, service.status().usedMicros)
    }

    @Test
    fun `tenant throttle is separate from global budget`() = runBlocking {
        val service = service(cap = 100_000)
        repeat(10) { service.search("tenant-1", input("request-$it-unique")) }
        assertEquals(
            "rate_limited",
            assertFailsWith<ImageSearchFailure> {
                    service.search("tenant-1", input("request-extra"))
                }
                .code,
        )
        service.search("tenant-2", input("request-other"))
        now = now.plusSeconds(61)
        service.search("tenant-1", input("request-later"))
        assertEquals(12, calls)
    }

    @Test
    fun `invalid requests do not reserve budget`() = runBlocking {
        val service = service()
        assertFailsWith<ImageSearchFailure> { service.search("tenant-1", input(query = "")) }
        assertEquals(0L, service.status().usedMicros)
    }

    @Test
    fun `parser removes duplicates and unsafe or missing urls`() {
        val results =
            parseBraveImages(
                """{"results":[
          {"title":"Tarte","url":"https://example.org/recipe","properties":{"url":"https://example.org/photo.jpg"},"thumbnail":{"src":"https://example.org/thumb.jpg"}},
          {"url":"https://example.org/other","properties":{"url":"https://example.org/photo.jpg"}},
          {"url":"javascript:alert(1)","properties":{"url":"https://example.org/b.jpg"}},
          {"url":"https://example.org/missing"}
        ]}"""
            )
        assertEquals(1, results.results.size)
        assertEquals("https://example.org/thumb.jpg", results.results.single().thumbnailUrl)
        assertEquals(emptyList(), parseBraveImages("""{"results":[]}""").results)
    }
}
