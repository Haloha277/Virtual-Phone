package com.duospace

import android.app.Activity
import android.app.admin.DevicePolicyManager
import android.content.Context
import android.os.Bundle

/** Applies only the profile label; no restrictive device policies are silently enabled. */
class AdminPolicyComplianceActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val manager = getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
        runCatching {
            manager.setProfileName(android.content.ComponentName(this, DuoSpaceAdminReceiver::class.java), "DuoSpace")
        }
        setResult(RESULT_OK)
        finish()
    }
}
