package com.mirabelle.server.observability

object LogRedaction {
    private val dataUrlPattern = Regex("data:image/[^\\s\\\"]+;base64,[^\\s\\\"]+")
    private val bearerPattern = Regex("(?i)\\bbearer\\s+[^\\s,;]+")
    private val sensitiveAssignmentPattern =
        Regex(
            "(?i)\\b(authorization|cookie|set-cookie|api[_-]?key|token|auth[_-]?token|secret|password|client[_-]?secret|exchange[_-]?token)\\b(\\s*[:=]\\s*)([\"']?)[^\\s,;\"'}]+"
        )
    private val unsafeClientTerms =
        Regex(
            "(?i)(exception|stacktrace|java\\.|kotlin\\.|org\\.|jdbc:|sqlite:|local\\.properties|/Users/|/private/|authorization|cookie|api[_-]?key|token|secret|password|bearer)"
        )

    fun redact(value: String?): String =
        value
            ?.let { dataUrlPattern.replace(it, "data:image/*;base64,[redacted]") }
            ?.let { bearerPattern.replace(it, "Bearer [redacted]") }
            ?.let { text ->
                sensitiveAssignmentPattern.replace(text) { match ->
                    "${match.groupValues[1]}${match.groupValues[2]}${match.groupValues[3]}[redacted]"
                }
            }
            ?.take(4_000) ?: ""

    fun safeClientMessage(value: String?, fallback: String): String {
        val redacted = redact(value).replace(Regex("\\s+"), " ").trim().take(240)
        return redacted.takeIf { it.isNotBlank() && !unsafeClientTerms.containsMatchIn(it) }
            ?: fallback
    }
}
