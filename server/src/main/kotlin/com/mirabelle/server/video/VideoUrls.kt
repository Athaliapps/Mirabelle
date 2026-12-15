package com.mirabelle.server.video

import java.net.URI
import java.net.URLDecoder

object VideoUrls {
    fun normalize(raw: String): String {
        require(raw.length <= 2048) { "invalid_url" }
        val uri = requireNotNull(runCatching { URI(raw.trim()) }.getOrNull()) { "invalid_url" }
        require(
            uri.scheme == "https" && uri.userInfo == null && uri.port == -1 && uri.fragment == null
        ) {
            "invalid_url"
        }
        val host = requireNotNull(uri.host?.lowercase()) { "invalid_url" }
        val path = uri.path.orEmpty()
        val query =
            uri.rawQuery.orEmpty().split('&').associate {
                val parts = it.split('=', limit = 2)
                parts[0] to URLDecoder.decode(parts.getOrElse(1) { "" }, "UTF-8")
            }
        require("list" !in query) { "playlist_not_supported" }
        val id =
            when (host) {
                "youtu.be" -> path.removePrefix("/").takeIf { '/' !in it }
                "youtube.com",
                "www.youtube.com",
                "m.youtube.com" ->
                    when {
                        path == "/watch" -> query["v"]
                        path.startsWith("/shorts/") -> path.removePrefix("/shorts/").trimEnd('/')
                        else -> null
                    }
                else -> null
            }
        if (id != null) {
            require(id.matches(Regex("[A-Za-z0-9_-]{11}"))) { "invalid_url" }
            return "https://www.youtube.com/watch?v=$id"
        }
        if (
            host in setOf("tiktok.com", "www.tiktok.com", "m.tiktok.com") &&
                path.matches(Regex("/@[A-Za-z0-9_.-]+/video/[0-9]+/?"))
        )
            return "https://www.tiktok.com${path.trimEnd('/')}"
        if (
            host in setOf("vm.tiktok.com", "vt.tiktok.com") &&
                path.matches(Regex("/[A-Za-z0-9]+/?"))
        )
            return "https://$host${path.trimEnd('/')}/"
        if (
            host in setOf("tiktok.com", "www.tiktok.com") &&
                path.matches(Regex("/t/[A-Za-z0-9]+/?"))
        )
            return "https://www.tiktok.com${path.trimEnd('/')}/"
        if (host in setOf("instagram.com", "www.instagram.com")) {
            if (path.matches(Regex("/share/(?:reel/)?[A-Za-z0-9_-]+/?")))
                return "https://www.instagram.com" + path.trimEnd('/') + "/"
            val post = Regex("/(?:[A-Za-z0-9_.]{1,30}/)?p/([A-Za-z0-9_-]+)/?").matchEntire(path)
            if (post != null) return "https://www.instagram.com/p/" + post.groupValues[1] + "/"
            val reel =
                Regex("/(?:[A-Za-z0-9_.]{1,30}/)?reels?/([A-Za-z0-9_-]+)/?").matchEntire(path)
            if (reel != null) return "https://www.instagram.com/reel/${reel.groupValues[1]}/"
        }
        throw IllegalArgumentException("unsupported_video_url")
    }

    fun platform(url: String): String =
        when (URI(url).host) {
            "www.youtube.com" -> "youtube"
            "www.instagram.com" -> "instagram"
            null -> "device"
            else -> "tiktok"
        }
}
