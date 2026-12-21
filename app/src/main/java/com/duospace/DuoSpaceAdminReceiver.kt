package com.duospace

import android.app.admin.DeviceAdminReceiver
import android.app.admin.DevicePolicyManager
import android.content.Context
import android.content.Intent
import android.content.ComponentName

class DuoSpaceAdminReceiver : DeviceAdminReceiver() {
    override fun onProfileProvisioningComplete(context: Context, intent: Intent) {
        super.onProfileProvisioningComplete(context, intent)
        val manager = context.getSystemService(DevicePolicyManager::class.java)
        runCatching { manager.setProfileName(ComponentName(context, DuoSpaceAdminReceiver::class.java), "DuoSpace") }
        val launch = context.packageManager.getLaunchIntentForPackage(context.packageName)
        launch?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        if (launch != null) context.startActivity(launch)
    }
}
