package com.duospace

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val Ink = Color(0xFF10111A)
private val Panel = Color(0xFF1A1C29)
private val Purple = Color(0xFF9B8CFF)
private val Muted = Color(0xFF9A9BAD)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { DuoSpaceApp() }
    }
}

@Composable
private fun DuoSpaceApp() {
    val context = LocalContext.current
    val store = remember { VaultStore(context) }
    var entries by remember { mutableStateOf(store.list()) }
    var unlocked by remember { mutableStateOf(false) }
    var selectedTab by remember { mutableStateOf(0) }
    var message by remember { mutableStateOf<String?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                val name = context.contentResolver.query(uri, null, null, null, null)?.use { c ->
                    val index = c.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                    if (c.moveToFirst() && index >= 0) c.getString(index) else "private-file"
                } ?: "private-file"
                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: error("Unable to read file")
                store.add(name, bytes)
                entries = store.list()
                message = "File encrypted and added to your space"
            }.onFailure { message = it.message ?: "Import failed" }
        }
    }

    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Purple, background = Ink, surface = Panel,
            onBackground = Color.White, onSurface = Color.White
        )
    ) {
        if (!unlocked) {
            LockScreen(
                onUnlock = {
                    val manager = BiometricManager.from(context)
                    val authenticators = BiometricManager.Authenticators.BIOMETRIC_STRONG or
                        BiometricManager.Authenticators.DEVICE_CREDENTIAL
                    if (manager.canAuthenticate(authenticators) == BiometricManager.BIOMETRIC_SUCCESS) {
                        val prompt = BiometricPrompt(
                            context as ComponentActivity,
                            ContextCompat.getMainExecutor(context),
                            object : BiometricPrompt.AuthenticationCallback() {
                                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                                    unlocked = true
                                }
                                override fun onAuthenticationError(code: Int, err: CharSequence) {
                                    message = err.toString()
                                }
                            }
                        )
                        prompt.authenticate(
                            BiometricPrompt.PromptInfo.Builder()
                                .setTitle("Unlock DuoSpace")
                                .setSubtitle("Verify to open your private space")
                                .setAllowedAuthenticators(authenticators)
                                .build()
                        )
                    } else {
                        message = "Set up a screen lock or biometric in Android Settings first."
                    }
                },
                message = message
            )
        } else {
            Scaffold(
                containerColor = Ink,
                bottomBar = {
                    NavigationBar(containerColor = Panel) {
                        NavigationBarItem(selectedTab == 0, { selectedTab = 0 },
                            icon = { Icon(Icons.Rounded.GridView, null) }, label = { Text("Home") })
                        NavigationBarItem(selectedTab == 1, { selectedTab = 1 },
                            icon = { Icon(Icons.Rounded.FolderLock, null) }, label = { Text("Vault") })
                        NavigationBarItem(selectedTab == 2, { selectedTab = 2 },
                            icon = { Icon(Icons.Rounded.Settings, null) }, label = { Text("Settings") })
                    }
                }
            ) { padding ->
                when (selectedTab) {
                    0 -> HomeScreen(entries.size, Modifier.padding(padding), onVault = { selectedTab = 1 })
                    1 -> VaultScreen(entries, Modifier.padding(padding),
                        onImport = { picker.launch(arrayOf("*/*")) },
                        onDelete = { id -> store.delete(id); entries = store.list() },
                        onOpen = { id ->
                            runCatching {
                                val bytes = store.read(id)
                                val name = entries.first { it.id == id }.name
                                val out = java.io.File(context.cacheDir, name)
                                out.writeBytes(bytes)
                                val share = Intent(Intent.ACTION_SEND).apply {
                                    type = context.contentResolver.getType(Uri.fromFile(out)) ?: "*/*"
                                    putExtra(Intent.EXTRA_STREAM, Uri.fromFile(out))
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(Intent.createChooser(share, "Open private file"))
                            }.onFailure { message = it.message }
                        })
                    else -> SettingsScreen(Modifier.padding(padding), onLock = { unlocked = false })
                }
            }
        }
        message?.let { text ->
            LaunchedEffect(text) { kotlinx.coroutines.delay(2800); message = null }
            SnackbarHost(hostState = remember { SnackbarHostState() }) {
                Snackbar { Text(text) }
            }
        }
    }
}

@Composable
private fun LockScreen(onUnlock: () -> Unit, message: String?) {
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF25213D), Ink)))) {
        Column(
            Modifier.align(Alignment.Center).padding(30.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(Modifier.size(88.dp).background(Purple.copy(alpha = .16f), CircleShape),
                contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.ShieldLock, null, tint = Purple, modifier = Modifier.size(42.dp))
            }
            Spacer(Modifier.height(24.dp))
            Text("DuoSpace", fontSize = 32.sp, fontWeight = FontWeight.Bold)
            Text("Your private space, separately kept", color = Muted)
            Spacer(Modifier.height(34.dp))
            Button(onClick = onUnlock, shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth().height(54.dp)) {
                Icon(Icons.Rounded.Fingerprint, null)
                Spacer(Modifier.width(10.dp))
                Text("Unlock private space")
            }
            if (message != null) {
                Spacer(Modifier.height(14.dp))
                Text(message, color = Color(0xFFFFB4AB))
            }
            Spacer(Modifier.height(22.dp))
            Text("Protected by your device authentication", color = Muted, fontSize = 12.sp)
        }
    }
}

@Composable
private fun HomeScreen(count: Int, modifier: Modifier, onVault: () -> Unit) {
    Column(modifier.fillMaxSize().padding(horizontal = 22.dp)) {
        Spacer(Modifier.height(20.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(SimpleDateFormat("EEEE, d MMMM", Locale.getDefault()).format(Date()),
                    color = Muted, fontSize = 13.sp)
                Text("Your second space", fontSize = 27.sp, fontWeight = FontWeight.Bold)
            }
            Box(Modifier.size(42.dp).background(Panel, CircleShape), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Shield, null, tint = Purple)
            }
        }
        Spacer(Modifier.height(26.dp))
        Box(Modifier.fillMaxWidth().height(170.dp)
            .background(Brush.linearGradient(listOf(Color(0xFF554A91), Color(0xFF292641))),
                RoundedCornerShape(26.dp)).padding(22.dp)) {
            Column(Modifier.align(Alignment.CenterStart)) {
                Text("DUOSPACE", color = Color.White.copy(.72f), fontSize = 11.sp, letterSpacing = 2.sp)
                Spacer(Modifier.height(8.dp))
                Text("A space of
 your own.", color = Color.White, fontSize = 25.sp,
                    fontWeight = FontWeight.Bold, lineHeight = 29.sp)
                Spacer(Modifier.height(8.dp))
                Text("Private files. Protected access.", color = Color.White.copy(.75f), fontSize = 12.sp)
            }
            Icon(Icons.Rounded.Layers, null, tint = Color.White.copy(.18f),
                modifier = Modifier.align(Alignment.CenterEnd).size(104.dp))
        }
        Spacer(Modifier.height(24.dp))
        Text("YOUR SPACE", color = Muted, fontSize = 11.sp, letterSpacing = 1.6.sp)
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            HomeTile("Private vault", "$count files", Icons.Rounded.FolderLock, Modifier.weight(1f), onVault)
            HomeTile("App isolation", "OS-level feature", Icons.Rounded.Apps, Modifier.weight(1f)) {}
        }
        Spacer(Modifier.height(18.dp))
        Text("Quick access", fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(18.dp))
            .clickable(onClick = onVault).padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Lock, null, tint = Purple)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Encrypted storage", fontWeight = FontWeight.Medium)
                Text("Files are encrypted before being saved", color = Muted, fontSize = 12.sp)
            }
            Icon(Icons.Rounded.ChevronRight, null, tint = Muted)
        }
        Spacer(Modifier.height(16.dp))
        Text("Note: Android apps cannot create a full second OS profile without system privileges.",
            color = Muted, fontSize = 11.sp, lineHeight = 16.sp)
    }
}

@Composable
private fun HomeTile(title: String, subtitle: String, icon: androidx.compose.ui.graphics.vector.ImageVector,
                     modifier: Modifier, onClick: () -> Unit) {
    Column(modifier.height(116.dp).background(Panel, RoundedCornerShape(20.dp))
        .clickable(onClick = onClick).padding(15.dp), verticalArrangement = Arrangement.SpaceBetween) {
        Icon(icon, null, tint = Purple, modifier = Modifier.size(24.dp))
        Column {
            Text(title, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            Text(subtitle, color = Muted, fontSize = 11.sp)
        }
    }
}

@Composable
private fun VaultScreen(entries: List<VaultEntry>, modifier: Modifier,
                        onImport: () -> Unit, onDelete: (String) -> Unit, onOpen: (String) -> Unit) {
    Column(modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        Spacer(Modifier.height(20.dp))
        Text("Private vault", fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Text("Encrypted files stored only inside DuoSpace", color = Muted, fontSize = 13.sp)
        Spacer(Modifier.height(20.dp))
        Button(onClick = onImport, modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = RoundedCornerShape(16.dp)) {
            Icon(Icons.Rounded.Add, null)
            Spacer(Modifier.width(8.dp))
            Text("Import files")
        }
        Spacer(Modifier.height(18.dp))
        if (entries.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Rounded.FolderOff, null, tint = Muted, modifier = Modifier.size(48.dp))
                    Spacer(Modifier.height(12.dp))
                    Text("Your vault is empty", fontWeight = FontWeight.SemiBold)
                    Text("Import a file to keep it private", color = Muted, fontSize = 12.sp)
                }
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                items(entries, key = { it.id }) { entry ->
                    Row(Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(16.dp))
                        .clickable { onOpen(entry.id) }.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.InsertDriveFile, null, tint = Purple)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(entry.name, fontWeight = FontWeight.Medium, maxLines = 1)
                            Text(entry.readableSize, color = Muted, fontSize = 11.sp)
                        }
                        IconButton(onClick = { onDelete(entry.id) }) {
                            Icon(Icons.Rounded.DeleteOutline, null, tint = Muted)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsScreen(modifier: Modifier, onLock: () -> Unit) {
    Column(modifier.fillMaxSize().padding(22.dp)) {
        Spacer(Modifier.height(20.dp))
        Text("Settings", fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(20.dp))
        Row(Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(18.dp))
            .clickable(onClick = onLock).padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Lock, null, tint = Purple)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Lock DuoSpace")
                Text("Return to the authentication screen", color = Muted, fontSize = 12.sp)
            }
            Icon(Icons.Rounded.ChevronRight, null, tint = Muted)
        }
        Spacer(Modifier.height(16.dp))
        Text("DuoSpace 0.1.0", color = Muted, fontSize = 12.sp)
        Text("A private companion space for Android.", color = Muted, fontSize = 12.sp)
    }
}
