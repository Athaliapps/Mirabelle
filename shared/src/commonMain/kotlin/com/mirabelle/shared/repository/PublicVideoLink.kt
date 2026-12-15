package com.mirabelle.shared.repository

import io.ktor.http.*

internal fun unavailable(): Nothing = throw VideoImportException("video_unavailable")

internal enum class VideoSite(val pageHosts: Set<String>, vararg val mediaDomains: String) {
    Instagram(setOf("instagram.com", "www.instagram.com"), "cdninstagram.com", "fbcdn.net"),
    TikTok(
        setOf("www.tiktok.com", "tiktok.com", "m.tiktok.com", "vm.tiktok.com", "vt.tiktok.com"),
        "tiktok.com",
        "tiktokcdn.com",
        "tiktokcdn-us.com",
        "tiktokv.com",
    ),
    YouTube(setOf("youtube.com", "www.youtube.com", "m.youtube.com", "youtu.be"));

    fun permitsMedia(url: Url): Boolean = mediaDomains.any { url.host.endsWith(".$it") }
}

internal fun secureUrl(raw: String): Url {
    if (!raw.startsWith("https://") || raw.length > 16384 || raw.any { it <= ' ' || it == '\\' })
        unavailable()
    val url =
        try {
            Url(raw)
        } catch (_: IllegalArgumentException) {
            unavailable()
        }
    if (
        url.protocol != URLProtocol.HTTPS ||
            url.port != 443 ||
            url.user != null ||
            url.password != null
    )
        unavailable()
    return url
}

internal data class PublicVideoLink(val site: VideoSite, val url: String, val id: String?) {
    companion object {
        private val reel = Regex("""/(?:[A-Za-z0-9_.]{1,30}/)?(reels?|p)/([A-Za-z0-9_-]+)/?""")
        private val tiktok = Regex("""/@[A-Za-z0-9_.-]+/video/([0-9]+)/?""")
        private val shortTikTok = Regex("""/(?:t/)?[A-Za-z0-9]+/?""")
        private val shortInstagram = Regex("""/share/(?:reel/)?[A-Za-z0-9_-]+/?""")
        private val youtube = Regex("""[A-Za-z0-9_-]{11}""")

        fun parse(input: String): PublicVideoLink {
            if (input.length > 2048) unavailable()
            val url = secureUrl(input)
            val host = url.host.lowercase()
            val site = VideoSite.entries.firstOrNull { host in it.pageHosts } ?: unavailable()
            val path = url.encodedPath
            return when (site) {
                VideoSite.Instagram -> {
                    if (shortInstagram.matches(path))
                        return PublicVideoLink(site, "https://www.instagram.com$path", null)
                    val match = reel.matchEntire(path)?.groupValues ?: unavailable()
                    val type = if (match[1] == "p") "p" else "reel"
                    val id = match[2]
                    PublicVideoLink(site, "https://www.instagram.com/$type/$id/", id)
                }
                VideoSite.TikTok -> {
                    if (
                        shortTikTok.matches(path) &&
                            (host in setOf("vm.tiktok.com", "vt.tiktok.com") ||
                                path.startsWith("/t/"))
                    )
                        return PublicVideoLink(site, "https://$host$path", null)
                    val id = tiktok.matchEntire(path)?.groupValues?.get(1) ?: unavailable()
                    PublicVideoLink(site, "https://www.tiktok.com" + path.trimEnd('/'), id)
                }
                VideoSite.YouTube -> {
                    if ("list" in url.parameters.names()) unavailable()
                    val id =
                        when {
                            host == "youtu.be" -> path.removePrefix("/")
                            path == "/watch" -> url.parameters["v"]
                            path.startsWith("/shorts/") ->
                                path.removePrefix("/shorts/").trimEnd('/')
                            else -> null
                        } ?: unavailable()
                    if (!youtube.matches(id)) unavailable()
                    PublicVideoLink(site, "https://www.youtube.com/watch?v=$id", id)
                }
            }
        }
    }
}
