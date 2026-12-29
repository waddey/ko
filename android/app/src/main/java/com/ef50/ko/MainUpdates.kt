package com.ef50.ko

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import com.ef50.ko.MainActivity.Companion.TAG

/* slot. for Android's own updates: installing a downloaded release. */

/** Asks Android's "install unknown apps" for slot. first, so the
 *  installer follows the download at once (Siham 2026-11-15). */
internal fun MainActivity.installUpdate() {
    if (nativeIsPlaying()) return
    if (pendingUpdateInstall.hasPending) {
        maybeOpenUpdateInstaller()
        return
    }
    if (!packageManager.canRequestPackageInstalls()) {
        try {
            updateAfterPermission = true
            SlotToast.makeText(this, "Allow ko. to install updates.",
                Toast.LENGTH_LONG).show()
            // About stays behind Android's page (it closed on the way
            // there and the player came back to the shelf, 2.4.1).
            nativeExternalBegin()
            returnFromSlotChild = true
            startActivity(Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:$packageName")))
            return
        } catch (error: Exception) {
            updateAfterPermission = false
            returnFromSlotChild = false
            nativeExternalReturn()
            SlotLog.w(TAG, "Cannot open the install permission; downloading first", error)
        }
    }
    slotUpdater.downloadAndInstall { apk ->
        if (!isDestroyed && !isFinishing) {
            pendingUpdateInstall.offer(apk)
            maybeOpenUpdateInstaller()
        }
    }
}

/** A verified download may finish during a short pause or focus loss.
 * Never drop it, start an installer behind another Activity, or open
 * it again automatically after the player cancels Android's installer. */
internal fun MainActivity.maybeOpenUpdateInstaller() {
    if (isDestroyed || isFinishing || !pendingUpdateInstall.hasPending) return
    val apk = pendingUpdateInstall.take(resumed, hasWindowFocus(), nativeIsPlaying()) ?: return
    if (!packageManager.canRequestPackageInstalls()) {
        SlotToast.makeText(this, "Allow ko. to install updates, then retry Install Update.",
            Toast.LENGTH_LONG).show()
        return
    }
    try {
        // Preserve About through onPause, including an installer cancel.
        nativeExternalBegin()
        returnFromSlotChild = true
        slotUpdater.startInstaller(apk)
    } catch (error: Exception) {
        returnFromSlotChild = false
        nativeExternalReturn()
        SlotLog.w(TAG, "User-confirmed installer not available; APK retained for retry", error)
        SlotToast.makeText(this, "Couldn't open Android installer. Retry Install Update.",
            Toast.LENGTH_LONG).show()
    }
}

internal fun MainActivity.switchToChannelRelease() {
    if (nativeIsPlaying()) return
    com.ef50.ko.ui.ConsoleStore.flush(this)
    keyEngine.save()
    SlotToast.makeText(this, "Downloading Stable release...", Toast.LENGTH_SHORT).show()
    slotUpdater.downloadChannelSwitch { result ->
        if (isDestroyed || isFinishing) return@downloadChannelSwitch
        when (result) {
            is SlotUpdater.ChannelSwitchResult.InPlaceReady -> {
                if (!packageManager.canRequestPackageInstalls()) {
                    pendingUpdateInstall.offer(result.apk)
                    updateAfterPermission = true
                    SlotToast.makeText(this, "Allow ko. to install updates.", Toast.LENGTH_LONG).show()
                    nativeExternalBegin()
                    returnFromSlotChild = true
                    runCatching {
                        startActivity(Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                            Uri.parse("package:$packageName")))
                    }
                } else {
                    pendingUpdateInstall.offer(result.apk)
                    maybeOpenUpdateInstaller()
                }
            }
            is SlotUpdater.ChannelSwitchResult.SavedForCleanSwitch -> {
                showSwitchToStableDialog(result.version, result.savedDisplayPath, result.releasePage)
            }
            is SlotUpdater.ChannelSwitchResult.Failed -> {
                SlotToast.makeText(this, result.message, Toast.LENGTH_LONG).show()
            }
        }
    }
}

private fun MainActivity.showSwitchToStableDialog(version: String, savedPath: String, releasePage: String) {
    val dialog = SlotModalDialog(
        this,
        "SWITCH TO STABLE v$version",
        "Verified APK saved to $savedPath.\n\n" +
            "Android blocks direct downgrades from a newer Beta versionCode. " +
            "Export a settings backup first, uninstall Beta, then open $savedPath in your file manager " +
            "(or wait for the next Stable release to auto-switch in-place).",
    )
    dialog.addButton("Export Settings Backup") {
        dialog.dismiss()
        openBackupExportPicker()
    }
    dialog.addButton("Uninstall Beta Now") {
        dialog.dismiss()
        runCatching {
            startActivity(Intent(Intent.ACTION_DELETE, Uri.parse("package:$packageName")))
        }
    }
    dialog.addButton("Open Release Page") {
        dialog.dismiss()
        runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(releasePage))) }
    }
    dialog.addButton("Wait for Next Stable") { dialog.dismiss() }
    dialog.show()
}
