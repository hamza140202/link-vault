package com.momostack.app

import com.google.android.play.core.install.model.InstallStatus
import com.google.android.play.core.install.model.UpdateAvailability
import com.momostack.app.update.FlexibleUpdatePolicy
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FlexibleUpdatePolicyTest {

    private val now = 1_800_000_000_000L

    private fun shouldStart(
        hasSeenOnboarding: Boolean = true,
        updateAvailability: Int = UpdateAvailability.UPDATE_AVAILABLE,
        flexibleAllowed: Boolean = true,
        installStatus: Int = InstallStatus.UNKNOWN,
        lastPromptedAtMs: Long = 0L
    ): Boolean = FlexibleUpdatePolicy.shouldStartFlexibleUpdate(
        hasSeenOnboarding = hasSeenOnboarding,
        updateAvailability = updateAvailability,
        flexibleAllowed = flexibleAllowed,
        installStatus = installStatus,
        lastPromptedAtMs = lastPromptedAtMs,
        nowMs = now
    )

    @Test
    fun availableFlexibleUpdateStartsOnLaunch() {
        assertTrue(shouldStart())
    }

    @Test
    fun onboardingOwnsTheFirstLaunch() {
        assertFalse(shouldStart(hasSeenOnboarding = false))
    }

    @Test
    fun noUpdateOrFlexibleNotAllowedDoesNotStart() {
        assertFalse(shouldStart(updateAvailability = UpdateAvailability.UPDATE_NOT_AVAILABLE))
        assertFalse(shouldStart(updateAvailability = UpdateAvailability.UNKNOWN))
        assertFalse(shouldStart(flexibleAllowed = false))
    }

    @Test
    fun inProgressDownloadIsNeverRestarted() {
        assertFalse(shouldStart(installStatus = InstallStatus.DOWNLOADING))
        assertFalse(shouldStart(installStatus = InstallStatus.DOWNLOADED))
        assertFalse(shouldStart(installStatus = InstallStatus.INSTALLING))
    }

    @Test
    fun declinedPromptStaysQuietThenAsksAgain() {
        assertFalse(shouldStart(lastPromptedAtMs = now - 60_000L))
        assertFalse(
            shouldStart(lastPromptedAtMs = now - FlexibleUpdatePolicy.REPROMPT_INTERVAL_MS + 1)
        )
        assertTrue(
            shouldStart(lastPromptedAtMs = now - FlexibleUpdatePolicy.REPROMPT_INTERVAL_MS)
        )
    }

    @Test
    fun developerTriggeredUpdateResumesDespiteThrottle() {
        assertTrue(
            shouldStart(
                updateAvailability = UpdateAvailability.DEVELOPER_TRIGGERED_UPDATE_IN_PROGRESS,
                lastPromptedAtMs = now - 60_000L
            )
        )
        // ...but still never over onboarding.
        assertFalse(
            shouldStart(
                hasSeenOnboarding = false,
                updateAvailability = UpdateAvailability.DEVELOPER_TRIGGERED_UPDATE_IN_PROGRESS
            )
        )
    }

    @Test
    fun restartPromptOnlyWhenDownloaded() {
        assertTrue(FlexibleUpdatePolicy.shouldPromptRestart(InstallStatus.DOWNLOADED))
        assertFalse(FlexibleUpdatePolicy.shouldPromptRestart(InstallStatus.DOWNLOADING))
        assertFalse(FlexibleUpdatePolicy.shouldPromptRestart(InstallStatus.INSTALLED))
        assertFalse(FlexibleUpdatePolicy.shouldPromptRestart(InstallStatus.FAILED))
    }
}
