package com.duospace

import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.os.Process
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val WorkAppsPanel = Color(0xFF1A1C29)
private val WorkAppsMuted = Color(0xFF9A9BAD)
private val WorkAppsAccent = Color(0xFF9B8CFF)

/**
 * Lists and launches apps already installed in the current Android user/profile.
 * This deliberately does not claim to enumerate or clone apps from the parent
 * profile: Android's cross-user package visibility and installation rules apply.
 */
@Composable
fun WorkProfileAppsSection(profileOwner: Boolean) {
    val context = LocalContext.current
    val launcherApps = remember(context) {
        context.getSystemService(LauncherApps::class.java)
    }
    var activities by remember { mutableStateOf<List<LauncherActivityInfo>>(emptyList()) }
    var error by remember { mutableStateOf<String?>(null) }
    var packageName by remember { mutableStateOf("") }
    var installMessage by remember { mutableStateOf<String?>(null) }
    val profileController = remember(context) { WorkProfileController(context) }
    val canInstallExisting = remember(profileOwner) {
        profileOwner && runCatching { profileController.canInstallExistingPackages() }.getOrDefault(false)
    }

    fun refreshApps() {
        if (!profileOwner) {
            activities = emptyList()
            error = null
            return
        }
        runCatching {
            launcherApps.getActivityList(null, Process.myUserHandle())
                .filterNot { it.applicationInfo.packageName == context.packageName }
                .distinctBy { it.applicationInfo.packageName }
                .sortedBy { it.label.toString().lowercase() }
        }.onSuccess {
            activities = it
            error = null
        }.onFailure {
            activities = emptyList()
            error = it.localizedMessage ?: "Android tidak mengizinkan daftar aplikasi dibaca."
        }
    }

    LaunchedEffect(profileOwner) { refreshApps() }

    Column(
        Modifier.fillMaxWidth()
            .background(WorkAppsPanel, RoundedCornerShape(18.dp))
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Apps, null, tint = WorkAppsAccent)
            Spacer(Modifier.padding(horizontal = 5.dp))
            Column(Modifier.weight(1f)) {
                Text("Aplikasi di Work Profile", fontWeight = FontWeight.SemiBold)
                Text(
                    "Daftar aplikasi yang sudah terpasang di profil ini.",
                    color = WorkAppsMuted,
                    fontSize = 11.sp
                )
            }
            Button(onClick = { refreshApps() }, enabled = profileOwner) {
                Icon(Icons.Rounded.Refresh, contentDescription = "Refresh")
            }
        }
        Spacer(Modifier.height(8.dp))
        if (profileOwner) {
            Text("Install aplikasi yang sudah tersedia di perangkat", fontWeight = FontWeight.Medium)
            Text(
                "Masukkan package name, misalnya com.example.app. Android hanya mengizinkan metode ini pada profil yang memenuhi aturan affiliation.",
                color = WorkAppsMuted, fontSize = 11.sp
            )
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(
                value = packageName,
                onValueChange = {
                    packageName = it.filterNot(Char::isWhitespace).take(180)
                    installMessage = null
                },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text("Package name") },
                placeholder = { Text("com.example.app") },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None)
            )
            Button(
                onClick = {
                    installMessage = runCatching {
                        val installed = profileController.installExistingPackage(packageName)
                        if (installed) "Permintaan instalasi dikirim ke Android."
                        else "Android tidak memasang paket tersebut. Coba instal dari Play Store Work Profile."
                    }.getOrElse { it.localizedMessage ?: "Instalasi ditolak oleh Android." }
                },
                enabled = canInstallExisting &&
                    packageName.matches(Regex("[A-Za-z0-9_]+(\\.[A-Za-z0-9_]+)+")),
                modifier = Modifier.fillMaxWidth()
            ) { Text("Install ke Work Profile") }
            if (!canInstallExisting) {
                Text(
                    "Tidak tersedia pada perangkat/profil ini: Android mensyaratkan affiliated profile owner. Gunakan Play Store di Work Profile untuk instalasi biasa.",
                    color = WorkAppsMuted, fontSize = 10.sp
                )
            }
            installMessage?.let {
                Text(it, color = WorkAppsMuted, fontSize = 11.sp)
            }
            Spacer(Modifier.height(12.dp))
        }
        when {
            !profileOwner -> Text(
                "Selesaikan setup Work Profile dan buka DuoSpace dari profil kerja untuk melihat aplikasinya.",
                color = WorkAppsMuted, fontSize = 12.sp
            )
            error != null -> Text(error!!, color = Color(0xFFFFB4AB), fontSize = 12.sp)
            activities.isEmpty() -> Text(
                "Belum ada aplikasi lain yang terdeteksi. Instal aplikasi melalui Play Store di Work Profile, lalu refresh.",
                color = WorkAppsMuted, fontSize = 12.sp
            )
            else -> activities.forEach { activity ->
                Row(
                    Modifier.fillMaxWidth()
                        .clickable {
                            runCatching {
                                launcherApps.startMainActivity(
                                    activity.componentName,
                                    Process.myUserHandle(),
                                    null,
                                    null
                                )
                            }.onFailure {
                                error = it.localizedMessage ?: "Aplikasi tidak dapat dibuka."
                            }
                        }
                        .padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(activity.label.toString(), fontWeight = FontWeight.Medium)
                        Text(
                            activity.applicationInfo.packageName,
                            color = WorkAppsMuted,
                            fontSize = 10.sp
                        )
                    }
                    Icon(Icons.Rounded.OpenInNew, contentDescription = "Buka aplikasi", tint = WorkAppsMuted)
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            "Batas Android: bagian ini hanya menampilkan dan membuka aplikasi yang sudah terpasang di Work Profile. Penyalinan atau instalasi aplikasi dari profil utama belum didukung.",
            color = WorkAppsMuted, fontSize = 10.sp, lineHeight = 14.sp
        )
    }
}
