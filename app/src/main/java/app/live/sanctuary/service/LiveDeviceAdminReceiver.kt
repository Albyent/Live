package app.live.sanctuary.service

import android.app.admin.DeviceAdminReceiver
import android.content.Context
import android.content.Intent

/**
 * Optional, non-destructive Device Admin receiver used strictly as an uninstall confirmation
 * shield when the user enables Solo Vault protection.
 *
 * SAFETY INVARIANT: Declares `<uses-policies />` (zero wipe, lock, or password policies).
 */
class LiveDeviceAdminReceiver : DeviceAdminReceiver() {

    override fun onDisableRequested(context: Context, intent: Intent): CharSequence {
        return "Your Solo Vault shield is protecting the commitment you made to yourself. " +
            "Take a quiet breath — are you sure you want to disable Live's uninstall guard?"
    }
}
