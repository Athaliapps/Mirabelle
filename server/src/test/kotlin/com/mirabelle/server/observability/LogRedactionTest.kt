package com.mirabelle.server.observability

import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class LogRedactionTest {
    @Test
    fun redactsSensitiveHeadersTokensAndImageDataUrls() {
        val redacted =
            LogRedaction.redact(
                "Authorization: Bearer abc123 Cookie=mirabelle_session=xyz api_key=secret data:image/png;base64,AAAABBBB"
            )

        assertContains(redacted, "Authorization: [redacted]")
        assertContains(redacted, "Cookie=[redacted]")
        assertContains(redacted, "api_key=[redacted]")
        assertContains(redacted, "data:image/*;base64,[redacted]")
        assertFalse(redacted.contains("abc123"))
        assertFalse(redacted.contains("AAAABBBB"))
    }

    @Test
    fun safeClientMessageKeepsUsefulValidationAndHidesUnsafeMessages() {
        assertEquals(
            "Enter a valid URL",
            LogRedaction.safeClientMessage("Enter a valid URL", fallback = "Bad request"),
        )
        assertEquals(
            "Bad request",
            LogRedaction.safeClientMessage(
                "token=super-secret value failed",
                fallback = "Bad request",
            ),
        )
    }
}
