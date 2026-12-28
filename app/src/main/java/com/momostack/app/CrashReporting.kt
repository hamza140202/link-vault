package com.momostack.app

import android.content.Context
import com.momostack.app.data.preferences.UserPreferences
import io.sentry.Sentry
import io.sentry.SentryOptions
import io.sentry.android.core.SentryAndroid
import io.sentry.protocol.SentryEvent

/**
 * Crash reporting via Sentry — errors only, privacy-first.
 *
 * What is sent when the app crashes: the stack trace, app version, and basic
 * device/OS context Sentry attaches by default. What is never sent:
 * saved links, notes, screenshot/OCR text, clipboard content, or any user
 * identity. That is enforced here, not just promised:
 *
 * - Manual init only (auto-init disabled in the manifest), and only when the
 *   user has not opted out (Settings > Privacy & Safety, on by default).
 * - sendDefaultPii is false.
 * - Tracing/performance is off (tracesSampleRate = 0), sessions are off,
 *   screenshots and view hierarchy are never attached.
 * - Breadcrumbs are dropped at capture time, so no navigation/click trail
 *   (which could carry titles or URLs) is ever recorded.
 * - beforeSend scrubs every event as a last line of defence: user, request
 *   data, breadcrumbs and extras are removed, and any URL that slipped into
 *   an exception message is redacted.
 *
 * The DSN is a public client key (it only permits sending events), not a
 * secret; it is safe to ship in the APK and keep in source.
 */
object CrashReporting {

    private const val DSN =
        "https://9b11a578e8b9ff758c2baa35ab788b8e@o4512662739156992.ingest.us.sentry.io/4512678929235968"

    private val URL_PATTERN = Regex("""https?://\S+""", RegexOption.IGNORE_CASE)

    /** Extra keys that must never leave the device, matched as substrings. */
    private val SENSITIVE_EXTRA_KEYS = listOf(
        "url", "link", "ocr", "text", "note", "title", "clipboard", "content"
    )

    fun initIfEnabled(context: Context, preferences: UserPreferences) {
        if (!preferences.isCrashReportingEnabled()) return
        SentryAndroid.init(context.applicationContext) { options ->
            options.dsn = DSN
            options.setSendDefaultPii(false)
            // Errors only: no performance tracing, no session tracking.
            options.setTracesSampleRate(0.0)
            options.setEnableAutoSessionTracking(false)
            options.setAttachScreenshot(false)
            options.setAttachViewHierarchy(false)
            // Drop every breadcrumb at capture time (URLs/titles live there).
            options.setBeforeBreadcrumb(
                SentryOptions.BeforeBreadcrumbCallback { _, _ -> null }
            )
            options.setBeforeSend(
                SentryOptions.BeforeSendCallback { event, _ -> scrub(event) }
            )
        }
    }

    /** Applies the opt-out toggle immediately, without needing a restart. */
    fun setEnabled(context: Context, preferences: UserPreferences, enabled: Boolean) {
        preferences.setCrashReportingEnabled(enabled)
        if (enabled) {
            initIfEnabled(context, preferences)
        } else {
            Sentry.close()
        }
    }

    internal fun scrub(event: SentryEvent): SentryEvent {
        event.user = null
        event.request = null
        event.breadcrumbs = null
        event.extras?.let { extras ->
            val kept = extras.filterKeys { key ->
                SENSITIVE_EXTRA_KEYS.none { key.contains(it, ignoreCase = true) }
            }
            event.extras = if (kept.isEmpty()) null else kept.toMutableMap()
        }
        event.message?.let { message ->
            message.formatted = message.formatted?.let { redactUrls(it) }
            message.message = message.message?.let { redactUrls(it) }
        }
        event.exceptions?.forEach { exception ->
            exception.value = exception.value?.let { redactUrls(it) }
        }
        return event
    }

    private fun redactUrls(value: String): String = URL_PATTERN.replace(value, "[url]")
}
