package com.mirabelle.shared.repository

import io.ktor.http.URLBuilder

/** Remote previews must be fetched by the server: image hosts may not allow browser CORS. */
fun imagePreviewUrl(baseUrl: String, sourceUrl: String): String =
    URLBuilder("${baseUrl.trimEnd('/')}/api/images/preview")
        .apply { parameters.append("url", sourceUrl) }
        .buildString()
