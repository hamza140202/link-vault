package com.momostack.app.update

import android.app.Activity
import android.content.Context
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import com.google.android.play.core.appupdate.AppUpdateInfo
import com.google.android.play.core.appupdate.AppUpdateManager
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.appupdate.AppUpdateOptions
import com.google.android.play.core.install.InstallStateUpdatedListener
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.install.model.InstallStatus
import com.google.android.play.core.install.model.UpdateAvailability

/**
 * Pure decision rules for the flexible in-app update flow, kept free of
 * Android and Play Core types (the Play constants are plain ints) so the
 * rules are unit-testable on the JVM.
 */
object FlexibleUpdatePolicy {

    /** How long a declined/dismissed prompt stays quiet before asking again. */
    const val REPROMPT_INTERVAL_MS: Long = 3L * 24 * 60 * 60 * 1000

    /**
     * Whether to start Play's flexible update flow now.
     *
     * Never during first-run onboarding: the welcome tour owns the first
     * launch, and an update prompt stacked on it would bury both. A flow
     * already in progress (downloading/downloaded) is never restarted, and
     * a prompt the user already saw stays quiet for [REPROMPT_INTERVAL_MS]
     * unless Play says a developer-triggered update is already in progress,
     * which must be resumed rather than abandoned.
     */
    fun shouldStartFlexibleUpdate(
        hasSeenOnboarding: Boolean,
        updateAvailability: Int,
        flexibleAllowed: Boolean,
        installStatus: Int,
        lastPromptedAtMs: Long,
        nowMs: Long
    ): Boolean {
        if (!hasSeenOnboarding) return false
        if (!flexibleAllowed) return false
        if (installStatus == InstallStatus.DOWNLOADING ||
            installStatus == InstallStatus.DOWNLOADED ||
            installStatus == InstallStatus.INSTALLING
        ) {
            return false
        }
        return when (updateAvailability) {
            UpdateAvailability.DEVELOPER_TRIGGERED_UPDATE_IN_PROGRESS -> true
            UpdateAvailability.UPDATE_AVAILABLE ->
                lastPromptedAtMs <= 0L || nowMs - lastPromptedAtMs >= REPROMPT_INTERVAL_MS
            else -> false
        }
    }

    /** A downloaded flexible update only installs after a restart prompt. */
    fun shouldPromptRestart(installStatus: Int): Boolean =
        installStatus == InstallStatus.DOWNLOADED
}

/**
 * Play Core flexible in-app updates: check on launch, download in the
 * background while the user keeps using the vault, then ask for a restart
 * through [onRestartReady] (the activity turns that into a snackbar).
 *
 * Everything here is best-effort. Sideloaded, debug and non-Play installs
 * simply fail the check; that is logged and otherwise invisible, never a
 * dialog and never a retry loop.
 *
 * Construct from `onCreate`: the activity-result launcher must be
 * registered before the activity reaches STARTED.
 */
class FlexibleInAppUpdater(
    private val activity: ComponentActivity,
    private val hasSeenOnboarding: () -> Boolean,
    private val onRestartReady: () -> Unit
) {
    private val appUpdateManager: AppUpdateManager =
        AppUpdateManagerFactory.create(activity.applicationContext)

    private val prefs = activity.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /** One flow start per process; a decline is not re-asked on every resume. */
    private var flowStartedThisProcess = false

    private val updateLauncher: ActivityResultLauncher<IntentSenderRequest> =
        activity.registerForActivityResult(
            ActivityResultContracts.StartIntentSenderForResult()
        ) { result ->
            // RESULT_OK: the user accepted and the download runs in the
            // background; the install listener reports when it is ready.
            // RESULT_CANCELED: they declined; lastPromptedAt already keeps
            // the prompt quiet for a few days.
            Log.i(TAG, "Flexible update flow finished with result ${result.resultCode}")
            if (result.resultCode != Activity.RESULT_OK) {
                flowStartedThisProcess = false
            }
        }

    private val installStateListener = InstallStateUpdatedListener { state ->
        when (state.installStatus()) {
            InstallStatus.DOWNLOADED -> onRestartReady()
            InstallStatus.FAILED, InstallStatus.CANCELED ->
                Log.w(TAG, "Flexible update install status ${state.installStatus()}")
            else -> Unit
        }
    }

    /** Call from `onResume`: listen, surface a finished download, check once. */
    fun onResume() {
        appUpdateManager.registerListener(installStateListener)
        checkForUpdate()
    }

    /** Call from `onPause` so the listener does not outlive the foreground. */
    fun onPause() {
        appUpdateManager.unregisterListener(installStateListener)
    }

    /**
     * Check for an update now. Safe to call repeatedly (launch, onboarding
     * dismissed): the policy and the per-process guard decide whether
     * anything is actually shown.
     */
    fun checkForUpdate() {
        if (!hasSeenOnboarding()) return
        appUpdateManager.appUpdateInfo
            .addOnSuccessListener { info -> onAppUpdateInfo(info) }
            .addOnFailureListener { error ->
                // Expected on non-Play installs (debug, sideload, emulator
                // without Play): no update channel, nothing to tell the user.
                Log.i(TAG, "In-app update check unavailable: ${error.message}")
            }
    }

    /** Install the downloaded update; Play restarts the app. */
    fun completeUpdate() {
        appUpdateManager.completeUpdate()
    }

    private fun onAppUpdateInfo(info: AppUpdateInfo) {
        if (FlexibleUpdatePolicy.shouldPromptRestart(info.installStatus())) {
            onRestartReady()
            return
        }
        if (flowStartedThisProcess) return
        val shouldStart = FlexibleUpdatePolicy.shouldStartFlexibleUpdate(
            hasSeenOnboarding = hasSeenOnboarding(),
            updateAvailability = info.updateAvailability(),
            flexibleAllowed = info.isUpdateTypeAllowed(AppUpdateType.FLEXIBLE),
            installStatus = info.installStatus(),
            lastPromptedAtMs = prefs.getLong(KEY_LAST_PROMPTED_AT, 0L),
            nowMs = System.currentTimeMillis()
        )
        if (!shouldStart) return
        flowStartedThisProcess = true
        prefs.edit().putLong(KEY_LAST_PROMPTED_AT, System.currentTimeMillis()).apply()
        try {
            appUpdateManager.startUpdateFlowForResult(
                info,
                updateLauncher,
                AppUpdateOptions.newBuilder(AppUpdateType.FLEXIBLE).build()
            )
        } catch (e: Exception) {
            // A failed start must never take the launch down with it.
            flowStartedThisProcess = false
            Log.w(TAG, "Could not start flexible update flow", e)
        }
    }

    private companion object {
        const val TAG = "InAppUpdate"
        const val PREFS_NAME = "in_app_update"
        const val KEY_LAST_PROMPTED_AT = "last_prompted_at_ms"
    }
}
