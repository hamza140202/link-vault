package com.momostack.app

import io.sentry.Breadcrumb
import io.sentry.protocol.Message
import io.sentry.protocol.Request
import io.sentry.protocol.SentryEvent
import io.sentry.protocol.SentryException
import io.sentry.protocol.User
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CrashReportingTest {

    @Test
    fun scrubRemovesUserRequestBreadcrumbsAndSensitiveExtras() {
        val event = SentryEvent().apply {
            user = User().apply { email = "someone@example.com" }
            request = Request().apply { url = "https://example.com/private" }
            breadcrumbs = mutableListOf(Breadcrumb().apply { message = "opened https://example.com" })
            extras = mutableMapOf(
                "saved_url" to "https://example.com/private",
                "ocr_text" to "secret screenshot text",
                "note_title" to "private note",
                "screen" to "home"
            )
            message = Message().apply {
                formatted = "failed loading https://example.com/private"
            }
            exceptions = mutableListOf(
                SentryException().apply {
                    type = "IllegalStateException"
                    value = "bad link https://example.com/private"
                }
            )
        }

        val scrubbed = CrashReporting.scrub(event)

        assertNull(scrubbed.user)
        assertNull(scrubbed.request)
        assertNull(scrubbed.breadcrumbs)
        assertEquals(mapOf("screen" to "home"), scrubbed.extras)
        assertEquals("failed loading [url]", scrubbed.message?.formatted)
        assertEquals("bad link [url]", scrubbed.exceptions?.first()?.value)
    }
}
