package com.mirabelle.shared.repository

import com.mirabelle.shared.dto.VideoTranscriptSegmentDto
import kotlinx.serialization.json.*

internal data class PublicVideoPage(
    val description: String,
    val seconds: Double? = null,
    val movie: String? = null,
    val captions: List<String> = emptyList(),
)

private fun JsonObject.obj(name: String) = get(name) as? JsonObject

private fun JsonObject.value(name: String) = (get(name) as? JsonPrimitive)?.contentOrNull

private fun JsonObject.items(name: String) =
    (get(name) as? JsonArray)?.filterIsInstance<JsonObject>().orEmpty()

private fun parseObject(value: String): JsonObject? =
    try {
        Json.parseToJsonElement(value) as? JsonObject
    } catch (_: IllegalArgumentException) {
        null
    }

// Read one JSON value from an inline script without executing the script.
private fun String.inlineValue(marker: String): String? {
    val index = indexOf(marker)
    if (index < 0) return null
    var first = index + marker.length
    while (first < length && this[first].isWhitespace()) first++
    if (first >= length || this[first] !in "{\"") return null
    var depth = 0
    var quoted = false
    var escaped = false
    for (i in first until length) {
        val c = this[i]
        when {
            escaped -> escaped = false
            quoted && c == '\\' -> escaped = true
            c == '"' -> quoted = !quoted
            !quoted && c == '{' -> depth++
            !quoted && c == '}' -> depth--
        }
        if (!quoted && depth == 0) return substring(first, i + 1)
        if (depth > 128) return null
    }
    return null
}

internal fun instagramPage(html: String, id: String): PublicVideoPage? {
    val raw = html.inlineValue("\"contextJSON\":") ?: return null
    val payload =
        try {
            Json.decodeFromString<String>(raw)
        } catch (_: IllegalArgumentException) {
            return null
        }
    val root = parseObject(payload) ?: return null
    if (root.obj("context")?.value("copyright_blocked") == "true") unavailable()
    val post = root.obj("gql_data")?.obj("shortcode_media") ?: return null
    if (
        post.value("shortcode") != id ||
            post.value("is_video") != "true" ||
            post.obj("owner")?.value("is_private") == "true"
    )
        unavailable()
    val caption =
        post.obj("edge_media_to_caption")?.items("edges")?.firstOrNull()?.obj("node")?.value("text")
    return PublicVideoPage(
        caption.orEmpty(),
        post.value("video_duration")?.toDoubleOrNull(),
        post.value("video_url"),
    )
}

internal fun tiktokPage(html: String, id: String): PublicVideoPage? {
    val start = html.indexOf("id=\"__UNIVERSAL_DATA_FOR_REHYDRATION__\"")
    if (start < 0) return null
    val body = html.indexOf('>', start) + 1
    val end = html.indexOf("</script>", body)
    if (body == 0 || end < body) return null
    val scope = parseObject(html.substring(body, end))?.obj("__DEFAULT_SCOPE__") ?: return null
    val detail =
        scope.obj("webapp.video-detail") ?: scope.obj("webapp.reflow.video.detail") ?: return null
    if (detail.value("statusCode")?.let { it != "0" } == true) unavailable()
    val item = detail.obj("itemInfo")?.obj("itemStruct") ?: return null
    if (
        item.value("id") != id ||
            item.obj("author")?.value("privateAccount") == "true" ||
            listOf("privateItem", "secret", "forFriend", "isProhibited", "takeDown").any {
                item.value(it) == "true"
            }
    )
        unavailable()
    val video = item.obj("video") ?: return null
    val downloadable =
        item.obj("item_control")?.value("can_download") != "false" &&
            item.obj("itemControl")?.value("canDownload") != "false" &&
            item.obj("author")?.value("downloadSetting")?.let { it == "0" } != false
    val media = video.value("downloadAddr")?.takeIf { it.isNotBlank() && downloadable }
    if (media != null && (video.value("size")?.toLongOrNull() ?: 0L) > 100_000_000L)
        throw VideoImportException("source_too_large")
    return PublicVideoPage(
        item.value("desc").orEmpty(),
        video.value("duration")?.toDoubleOrNull(),
        media,
    )
}

internal fun youtubePage(html: String, id: String, language: String): PublicVideoPage? {
    val player =
        html.inlineValue("ytInitialPlayerResponse = ")
            ?: html.inlineValue("ytInitialPlayerResponse=")
            ?: return null
    val root = parseObject(player) ?: return null
    val details = root.obj("videoDetails") ?: return null
    if (
        details.value("videoId") != id ||
            details.value("isPrivate") == "true" ||
            details.value("isLive") == "true" ||
            root.obj("playabilityStatus")?.value("status") != "OK"
    )
        unavailable()
    val tracks =
        root
            .obj("captions")
            ?.obj("playerCaptionsTracklistRenderer")
            ?.items("captionTracks")
            .orEmpty()
    val captions =
        tracks
            .sortedWith(
                compareBy<JsonObject> {
                        it.value("languageCode")?.substringBefore('-') !=
                            language.substringBefore('-')
                    }
                    .thenBy { it.value("kind") == "asr" }
            )
            .mapNotNull { it.value("baseUrl") }
            .distinct()
    return PublicVideoPage(
        details.value("shortDescription").orEmpty(),
        details.value("lengthSeconds")?.toDoubleOrNull(),
        captions = captions,
    )
}

private val postTag =
    Regex("""<meta\s+property=["']og:url["']\s+content="([^"]*)"""", RegexOption.IGNORE_CASE)

private val descriptionTag =
    Regex(
        """<meta\s+property=["']og:description["']\s+content="([^"]*)"""",
        RegexOption.IGNORE_CASE,
    )
private val entity = Regex("""&(#x[0-9a-fA-F]{1,6}|#[0-9]{1,7}|amp|lt|gt|quot|apos|nbsp);""")

private fun String.plainText() =
    entity.replace(this) { match ->
        val name = match.groupValues[1]
        when (name) {
            "amp" -> "&"
            "lt" -> "<"
            "gt" -> ">"
            "quot" -> "\""
            "apos" -> "'"
            "nbsp" -> " "
            else -> {
                val n =
                    if (name.startsWith("#x")) name.drop(2).toIntOrNull(16)
                    else name.drop(1).toIntOrNull()
                when {
                    n == null || n !in 1..0x10ffff || n in 0xd800..0xdfff -> ""
                    n < 65536 -> n.toChar().toString()
                    else ->
                        (0xd800 + ((n - 65536) shr 10)).toChar().toString() +
                            (0xdc00 + (n and 1023)).toChar()
                }
            }
        }
    }

internal fun instagramDescription(html: String, id: String): PublicVideoPage {
    val address = postTag.find(html)?.groupValues?.get(1)?.plainText() ?: unavailable()
    val post = PublicVideoLink.parse(address)
    if (post.site != VideoSite.Instagram || post.id != id) unavailable()
    val text = descriptionTag.find(html)?.groupValues?.get(1)?.plainText() ?: unavailable()
    val caption = text.substringAfter(": \"", text).removeSuffix("\".").trim()
    return PublicVideoPage(caption)
}

private val transcriptLine = Regex("""<text\b[^>]*\bstart="([0-9.]+)"[^>]*>([^<]*)</text>""")
private val timedLine = Regex("""<p\s+t="(\d+)"[^>]*>([\s\S]*?)</p>""")

internal fun publicCaptions(content: String, seconds: Double): List<VideoTranscriptSegmentDto> {
    val segments = mutableListOf<VideoTranscriptSegmentDto>()
    var length = 0
    fun add(ms: Long?, line: String) {
        val text = line.trim()
        if (ms == null || ms < 0 || ms > seconds * 1000 || text.isEmpty()) return
        length += text.length
        if (segments.size >= 2000 || length > 100000) throw VideoImportException("source_too_large")
        segments.add(VideoTranscriptSegmentDto(text, ms))
    }
    if (content.trimStart().startsWith("{")) {
        for (event in parseObject(content)?.items("events").orEmpty()) {
            val line = event.items("segs").joinToString("") { it.value("utf8").orEmpty() }
            add(event.value("tStartMs")?.toLongOrNull(), line)
        }
    } else {
        for (match in transcriptLine.findAll(content)) {
            add(
                match.groupValues[1].toDoubleOrNull()?.times(1000)?.toLong(),
                match.groupValues[2].plainText(),
            )
        }
        if (segments.isEmpty())
            for (match in timedLine.findAll(content)) {
                add(
                    match.groupValues[1].toLongOrNull(),
                    match.groupValues[2].replace(Regex("<[^>]+>"), "").plainText(),
                )
            }
    }
    return segments
}
