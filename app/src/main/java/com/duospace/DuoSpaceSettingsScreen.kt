package com.duospace

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight

private val SettingsInk = Color(0xFF9A9BAD)
private val SettingsPanel = Color(0xFF1A1C29)
private val SettingsPurple = Color(0xFF9B8CFF)

@Composable
fun DuoSpaceSettingsScreen(
    modifier: Modifier,
    profileSupported: Boolean,
    profileOwner: Boolean,
    profileCanProvision: Boolean,
    onSetupProfile: () -> Unit,
    onCreateBackup: (String) -> Unit,
    onRestoreBackup: (String) -> Unit,
    notificationsEnabled: Boolean,
    lockTimeoutMs: Long,
    onLockTimeoutChange: (Long) -> Unit,
    onNotificationsToggle: (Boolean) -> Unit,
    onLock: () -> Unit
) {
    var backupMode by remember { mutableStateOf<String?>(null) }
    var passphrase by remember { mutableStateOf("") }
    var showDiagnostics by remember { mutableStateOf(false) }

    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(22.dp)) {
        Spacer(Modifier.height(20.dp))
        Text("App Settings", fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Text("DuoSpace preferences and system controls", color = SettingsInk, fontSize = 13.sp)
        Spacer(Modifier.height(22.dp))

        GroupTitle("SECURITY")
        ActionRow("Lock DuoSpace", "End this session and require authentication", Icons.Rounded.Lock, onLock)
        LockTimeoutRow(lockTimeoutMs, onLockTimeoutChange)
        ToggleRow("Private notifications", "Generic alerts only; private content stays hidden",
            notificationsEnabled, onNotificationsToggle)

        Spacer(Modifier.height(22.dp))
        GroupTitle("APP SPACE · ANDROID WORK PROFILE")
        Column(Modifier.fillMaxWidth().background(SettingsPanel, RoundedCornerShape(18.dp)).padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Work, null, tint = SettingsPurple)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(if (profileOwner) "Managed Profile active" else "Managed Profile not configured",
                        fontWeight = FontWeight.SemiBold)
                    Text(
                        when {
                            profileOwner -> "DuoSpace is registered as profile owner."
                            !profileSupported -> "This device does not report managed-user support."
                            !profileCanProvision -> "Android currently blocks profile provisioning."
                            else -> "Android will guide you through setup and system consent."
                        }, color = SettingsInk, fontSize = 12.sp
                    )
                }
                Icon(Icons.Rounded.Shield, null,
                    tint = if (profileOwner) Color(0xFF3BD49A) else SettingsInk)
            }
            Spacer(Modifier.height(14.dp))
            Button(
                onClick = onSetupProfile,
                enabled = !profileOwner && profileCanProvision,
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = RoundedCornerShape(14.dp)
            ) { Text(if (profileOwner) "Profile configured" else "Set up Work Profile") }
            Text(
                "Creates an Android-managed profile, not a virtual phone. Android/OEM support and user approval are required. Apps and data are not copied automatically.",
                color = SettingsInk, fontSize = 11.sp, lineHeight = 16.sp
            )
        }

        WorkProfileAppsSection(profileOwner = profileOwner)

        Spacer(Modifier.height(22.dp))
        GroupTitle("BACKUP & RESTORE")
        Column(Modifier.fillMaxWidth().background(SettingsPanel, RoundedCornerShape(18.dp)).padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Lock, null, tint = SettingsPurple)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text("Encrypted portable backup", fontWeight = FontWeight.SemiBold)
                    Text("AES-256-GCM · passphrase-derived key · cross-device restore",
                        color = SettingsInk, fontSize = 11.sp)
                }
            }
            Spacer(Modifier.height(12.dp))
            Button(onClick = { backupMode = "create"; passphrase = "" },
                modifier = Modifier.fillMaxWidth().height(48.dp), shape = RoundedCornerShape(14.dp)) {
                Icon(Icons.Rounded.Backup, null)
                Spacer(Modifier.width(8.dp))
                Text("Create encrypted backup")
            }
            OutlinedButton(onClick = { backupMode = "restore"; passphrase = "" },
                modifier = Modifier.fillMaxWidth().height(48.dp), shape = RoundedCornerShape(14.dp)) {
                Icon(Icons.Rounded.Restore, null)
                Spacer(Modifier.width(8.dp))
                Text("Restore from backup")
            }
            Text(
                "Keep the passphrase safe; DuoSpace cannot recover it. Restore adds files to the current vault and does not erase existing items. Work Profile apps and sessions are not included.",
                color = SettingsInk, fontSize = 11.sp, lineHeight = 16.sp
            )
        }

        Spacer(Modifier.height(22.dp))
        GroupTitle("APPEARANCE & EXPERIENCE")
        Column(Modifier.fillMaxWidth().background(SettingsPanel, RoundedCornerShape(18.dp)).padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Palette, null, tint = SettingsPurple)
                Spacer(Modifier.width(10.dp))
                Column {
                    Text("Dark appearance", fontWeight = FontWeight.Medium)
                    Text("Current release uses DuoSpace dark theme", color = SettingsInk, fontSize = 12.sp)
                }
            }
            Divider(color = Color.White.copy(alpha = .08f), modifier = Modifier.padding(vertical = 12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Animation, null, tint = SettingsPurple)
                Spacer(Modifier.width(10.dp))
                Column {
                    Text("Motion and transitions", fontWeight = FontWeight.Medium)
                    Text("Navigation follows the app's motion design", color = SettingsInk, fontSize = 12.sp)
                }
            }
        }

        Spacer(Modifier.height(22.dp))
        GroupTitle("DIAGNOSTICS")
        ActionRow("About DuoSpace", "Version 1.0.0 · Native Android private-space companion",
            Icons.Rounded.Info) { showDiagnostics = !showDiagnostics }
        if (showDiagnostics) {
            Text(
                "Local vault keys are protected by Android Keystore. Portable backups use a separate passphrase-derived encryption key. Managed Profile provisioning is controlled by Android. No cloud account or remote backup server is configured.",
                color = SettingsInk, fontSize = 12.sp, lineHeight = 18.sp,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)
            )
        }
        Spacer(Modifier.height(20.dp))
    }

    if (backupMode != null) {
        AlertDialog(
            onDismissRequest = { backupMode = null; passphrase = "" },
            title = { Text(if (backupMode == "create") "Create encrypted backup" else "Restore encrypted backup") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(if (backupMode == "create")
                        "Choose a strong passphrase with at least 10 characters. It encrypts the backup independently from this device."
                    else "Enter the exact passphrase used when this backup was created.")
                    OutlinedTextField(
                        value = passphrase,
                        onValueChange = { passphrase = it.take(128) },
                        label = { Text("Backup passphrase") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation()
                    )
                }
            },
            confirmButton = {
                TextButton(enabled = passphrase.length >= 10, onClick = {
                    val mode = backupMode
                    val secret = passphrase
                    backupMode = null
                    passphrase = ""
                    if (mode == "create") onCreateBackup(secret) else onRestoreBackup(secret)
                }) { Text("Continue") }
            },
            dismissButton = {
                TextButton(onClick = { backupMode = null; passphrase = "" }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun GroupTitle(value: String) {
    Text(value, color = SettingsInk, fontSize = 11.sp, letterSpacing = 1.4.sp,
        fontWeight = FontWeight.Bold)
    Spacer(Modifier.height(10.dp))
}

@Composable
private fun ActionRow(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit
) {
    Row(Modifier.fillMaxWidth().background(SettingsPanel, RoundedCornerShape(18.dp))
        .clickable(onClick = onClick).padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = SettingsPurple)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.Medium)
            Text(subtitle, color = SettingsInk, fontSize = 12.sp)
        }
        Icon(Icons.Rounded.ChevronRight, null, tint = SettingsInk)
    }
    Spacer(Modifier.height(10.dp))
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(Modifier.fillMaxWidth().background(SettingsPanel, RoundedCornerShape(18.dp)).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.Medium)
            Text(subtitle, color = SettingsInk, fontSize = 12.sp)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
    Spacer(Modifier.height(10.dp))
}


@Composable
private fun LockTimeoutRow(
    selectedMillis: Long,
    onSelected: (Long) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val selected = LockTimeoutPolicy.options.firstOrNull { it.millis == selectedMillis }
        ?: LockTimeoutPolicy.options.first()
    Box(
        Modifier.fillMaxWidth().background(SettingsPanel, RoundedCornerShape(18.dp))
            .clickable { expanded = true }.padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Lock when leaving DuoSpace", fontWeight = FontWeight.Medium)
                Text(
                    "Current: ${selected.label}. The app locks automatically when you return after this period.",
                    color = SettingsInk, fontSize = 12.sp
                )
            }
            Icon(Icons.Rounded.ExpandMore, null, tint = SettingsInk)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            LockTimeoutPolicy.options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(option.label) },
                    onClick = {
                        onSelected(option.millis)
                        expanded = false
                    },
                    trailingIcon = {
                        if (option.millis == selectedMillis) {
                            Icon(Icons.Rounded.Check, null, tint = SettingsPurple)
                        }
                    }
                )
            }
        }
    }
    Spacer(Modifier.height(10.dp))
}
