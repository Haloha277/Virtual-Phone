package com.duospace

import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.UserManager

/**
 * Work Profile capability boundary. Provisioning is always delegated to Android;
 * this app never attempts to create or impersonate an OS profile itself.
 */
class WorkProfileController(private val context: Context) {
    private val policy = context.getSystemService(DevicePolicyManager::class.java)
    private val users = context.getSystemService(UserManager::class.java)
    private val admin = ComponentName(context, DuoSpaceAdminReceiver::class.java)

    fun isSupported(): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            context.packageManager.hasSystemFeature(PackageManager.FEATURE_MANAGED_USERS)

    fun isProfileOwner(): Boolean =
        runCatching { policy.isProfileOwnerApp(context.packageName) }.getOrDefault(false)

    fun isProfileProvisioningAllowed(): Boolean =
        isSupported() && !isProfileOwner() &&
            !users.hasUserRestriction(UserManager.DISALLOW_ADD_MANAGED_PROFILE) &&
            runCatching { policy.isProvisioningAllowed(DevicePolicyManager.ACTION_PROVISION_MANAGED_PROFILE) }.getOrDefault(false)

    /** Android limits installExistingPackage to eligible affiliated managed profiles. */
    fun canInstallExistingPackages(): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && isProfileOwner() &&
            runCatching { policy.isAffiliatedUser }.getOrDefault(false)

    fun provisioningIntent(): Intent {
        check(isProfileProvisioningAllowed()) { "Managed Profile provisioning is unavailable on this device" }
        return Intent(DevicePolicyManager.ACTION_PROVISION_MANAGED_PROFILE).apply {
            putExtra(DevicePolicyManager.EXTRA_PROVISIONING_DEVICE_ADMIN_COMPONENT_NAME, admin)
            putExtra(DevicePolicyManager.EXTRA_PROVISIONING_SKIP_ENCRYPTION, false)
        }
    }

    fun installExistingPackage(packageName: String): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return false
        require(packageName.matches(Regex("[A-Za-z0-9_]+(\\.[A-Za-z0-9_]+)+"))) {
            "Invalid package name"
        }
        check(isProfileOwner()) { "DuoSpace must be the Work Profile owner first" }
        check(canInstallExistingPackages()) {
            "Android does not allow installing existing packages from this profile. Install the app separately inside the Work Profile instead."
        }
        return policy.installExistingPackage(admin, packageName)
    }

}
