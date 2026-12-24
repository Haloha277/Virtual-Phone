package com.duospace

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.net.VpnService
import android.os.Bundle
import androidx.fragment.app.FragmentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.ui.window.DialogProperties
import androidx.compose.runtime.*
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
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

class MainActivity : FragmentActivity() {
    var incomingShareUris by mutableStateOf<List<Uri>>(emptyList())
        private set
    var incomingShareText by mutableStateOf<String?>(null)
        private set

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
        if (android.os.Build.VERSION.SDK_INT >= 33) setRecentsScreenshotEnabled(false)
        captureShareIntent(intent)
        setContent {
            DuoSpaceApp(
                incomingShareUris = incomingShareUris,
                incomingShareText = incomingShareText,
                onShareHandled = { incomingShareUris = emptyList(); incomingShareText = null }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        captureShareIntent(intent)
    }

    @Suppress("DEPRECATION")
    private fun captureShareIntent(source: Intent?) {
        if (source?.action != Intent.ACTION_SEND && source?.action != Intent.ACTION_SEND_MULTIPLE) return
        val sharedUris = when (source.action) {
            Intent.ACTION_SEND_MULTIPLE -> source.getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM).orEmpty()
            else -> listOfNotNull(source.getParcelableExtra<Uri>(Intent.EXTRA_STREAM))
        }
        val clipUris = source.clipData?.let { clip ->
            (0 until clip.itemCount).mapNotNull { index -> clip.getItemAt(index).uri }
        }.orEmpty()
        incomingShareUris = (sharedUris + clipUris).distinct().take(50)
        incomingShareText = source.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString()?.take(100_000)
    }
}

@Composable
private fun DuoSpaceApp(incomingShareUris: List<Uri>, incomingShareText: String?, onShareHandled: () -> Unit) {
    val context = LocalContext.current
    val store = remember { EncryptedPrivateSpaceRepository(context) }
    val backupStore = remember { VaultStore(context) }
    val profileController = remember { WorkProfileController(context) }
    var profileOwner by remember { mutableStateOf(profileController.isProfileOwner()) }
    var pendingBackupPassphrase by remember { mutableStateOf("") }
    val preferences = remember { context.getSharedPreferences("duospace_preferences", android.content.Context.MODE_PRIVATE) }
    var notificationsEnabled by remember { mutableStateOf(preferences.getBoolean("private_notifications", false)) }
    var lockTimeoutMs by remember { mutableStateOf(preferences.getLong("lock_timeout_ms", LockTimeoutPolicy.IMMEDIATE)) }
    var message by remember { mutableStateOf<String?>(null) }
    var pendingMoveUris by remember { mutableStateOf<List<Uri>>(emptyList()) }
    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        notificationsEnabled = granted
        preferences.edit().putBoolean("private_notifications", granted).apply()
        if (!granted) message = "Notification permission was not granted"
    }
    var entries by remember { mutableStateOf(emptyList<VaultEntry>()) }
    LaunchedEffect(store) {
        entries = withContext(Dispatchers.IO) { store.items() }
    }
    var unlocked by remember { mutableStateOf(false) }
    var backgroundedAtMs by remember { mutableStateOf<Long?>(null) }
    var previewNote by remember { mutableStateOf<Pair<String, String>?>(null) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                backgroundedAtMs = android.os.SystemClock.elapsedRealtime()
                if (lockTimeoutMs == LockTimeoutPolicy.IMMEDIATE) unlocked = false
                previewNote = null
            }
            if (event == Lifecycle.Event.ON_RESUME) {
                profileOwner = profileController.isProfileOwner()
                if (unlocked && LockTimeoutPolicy.shouldLock(
                        lockTimeoutMs, backgroundedAtMs, android.os.SystemClock.elapsedRealtime()
                    )) {
                    unlocked = false
                }
                backgroundedAtMs = null
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    var selectedTab by remember { mutableStateOf(0) }
    var deleteMode by remember { mutableStateOf(false) }
    val favoritePackages = remember {
        mutableStateListOf<String>().apply {
            addAll(preferences.getStringSet("launcher_favorites", emptySet()).orEmpty())
        }
    }
    var pendingExportId by remember { mutableStateOf<String?>(null) }
    val vpnController = remember { WireGuardController(context) }
    val scope = rememberCoroutineScope()
    var vpnConfigured by remember { mutableStateOf(false) }
    var vpnConnected by remember { mutableStateOf(false) }
    var vpnBusy by remember { mutableStateOf(false) }
    var vpnMessage by remember { mutableStateOf("Import a WireGuard .conf file to configure your connection.") }

    fun connectVpn() {
        scope.launch {
            vpnBusy = true
            vpnMessage = "Connecting securely…"
            try {
                withContext(Dispatchers.IO) { vpnController.connect() }
                vpnConnected = true
                vpnMessage = "WireGuard tunnel connected"
            } catch (e: Exception) {
                vpnMessage = e.message ?: "Could not connect. Check your VPN configuration and network."
            } finally { vpnBusy = false }
        }
    }
    fun disconnectVpn() {
        scope.launch {
            vpnBusy = true
            try {
                withContext(Dispatchers.IO) { vpnController.disconnect() }
                vpnConnected = false
                vpnMessage = "VPN disconnected"
            } catch (e: Exception) {
                vpnMessage = e.message ?: "Could not disconnect"
            } finally { vpnBusy = false }
        }
    }
    val vpnPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) runCatching {
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: error("Unable to read configuration")
            vpnController.loadConfiguration(bytes)
            vpnConfigured = true
            vpnMessage = "WireGuard configuration loaded. Connect when ready."
        }.onFailure { vpnMessage = it.message ?: "Invalid WireGuard configuration" }
    }
    val vpnConsent = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK) connectVpn()
        else vpnMessage = "VPN permission was not granted"
    }
    val backupCreateLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/vnd.duospace.backup")) { uri ->
        val passphrase = pendingBackupPassphrase
        pendingBackupPassphrase = ""
        if (uri != null) scope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    val output = context.contentResolver.openOutputStream(uri) ?: error("Unable to create backup")
                    output.use { backupStore.exportEncryptedBackup(it, passphrase.toCharArray()) }
                }
                message = "Encrypted backup created"
            }.onFailure { message = it.message ?: "Backup failed" }
        }
    }
    val backupRestoreLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val passphrase = pendingBackupPassphrase
        pendingBackupPassphrase = ""
        if (uri != null) scope.launch {
            runCatching {
                val restored = withContext(Dispatchers.IO) {
                    val input = context.contentResolver.openInputStream(uri) ?: error("Unable to read backup")
                    input.use { backupStore.restoreEncryptedBackup(it, passphrase.toCharArray()) }
                }
                entries = withContext(Dispatchers.IO) { store.items() }
                message = "$restored items restored from encrypted backup"
            }.onFailure { message = it.message ?: "Restore failed" }
        }
    }
    val profileSetupLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        profileOwner = profileController.isProfileOwner()
        message = if (profileOwner) "DuoSpace Work Profile is ready" else "Setup flow returned. Open DuoSpace with the Work badge to verify profile status."
    }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("*/*")) { uri ->
        val id = pendingExportId
        pendingExportId = null
        if (uri != null && id != null) scope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    val output = context.contentResolver.openOutputStream(uri)
                        ?: error("Unable to create destination")
                    output.use { target -> store.openFile(id).use { it.copyTo(target) } }
                }
                message = "File exported safely"
            }.onFailure { message = it.message ?: "Export failed" }
        }
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris: List<Uri> ->
        if (uris.isNotEmpty()) scope.launch {
            val (importedUris, failedCount) = withContext(Dispatchers.IO) {
                val succeeded = mutableListOf<Uri>()
                var failed = 0
                uris.distinct().forEach { uri ->
                    val result = runCatching {
                        val name = context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                            val index = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                            if (cursor.moveToFirst() && index >= 0) cursor.getString(index) else "private-file"
                        } ?: "private-file"
                        val mime = context.contentResolver.getType(uri) ?: "application/octet-stream"
                        val input = context.contentResolver.openInputStream(uri) ?: error("Unable to read $name")
                        store.importFile(name, input, mime)
                    }
                    if (result.isSuccess) succeeded += uri else failed++
                }
                succeeded to failed
            }
            entries = withContext(Dispatchers.IO) { store.items() }
            pendingMoveUris = importedUris
            message = when {
                importedUris.isEmpty() -> "Tidak ada file berhasil diimpor. $failedCount file gagal."
                failedCount == 0 && importedUris.size == 1 -> "File berhasil dienkripsi dan ditambahkan ke DuoSpace."
                failedCount == 0 -> "${importedUris.size} file berhasil dienkripsi dan ditambahkan ke DuoSpace."
                else -> "${importedUris.size} file berhasil dienkripsi; $failedCount file gagal. Hanya file yang berhasil diimpor yang ditawarkan untuk dihapus dari lokasi asal."
            }
            if (notificationsEnabled && importedUris.isNotEmpty()) {
                PrivateNotifications.post(context, "${importedUris.size} file securely added to your private space.")
            }
        }
    }

    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Purple, background = Ink, surface = Panel,
            onBackground = Color.White, onSurface = Color.White
        )
    ) {
        if (unlocked && pendingMoveUris.isNotEmpty()) {
            AlertDialog(
                onDismissRequest = { pendingMoveUris = emptyList() },
                title = { Text("Hapus file asli?") },
                text = { Text("Salinan terenkripsi sudah tersimpan di DuoSpace. Jika diizinkan penyedia file, DuoSpace dapat menghapus file asli agar proses pemindahan selesai. Jika ditolak, file asli tetap ada.") },
                confirmButton = {
                    TextButton(onClick = {
                        val originals = pendingMoveUris
                        pendingMoveUris = emptyList()
                        scope.launch {
                            val deleted = withContext(Dispatchers.IO) {
                                originals.count { uri ->
                                    runCatching { android.provider.DocumentsContract.deleteDocument(context.contentResolver, uri) }
                                        .getOrDefault(false)
                                }
                            }
                            message = if (deleted == originals.size) "File berhasil dipindahkan: salinan terenkripsi tersimpan dan file asli dihapus."
                                else "$deleted dari ${originals.size} file asli dihapus. Salinan terenkripsi tetap aman; file yang ditolak penyedia tetap berada di lokasi asal."
                        }
                    }) { Text("Hapus file asli") }
                },
                dismissButton = {
                    TextButton(onClick = { pendingMoveUris = emptyList(); message = "Salinan terenkripsi tersimpan. File asli tidak dihapus." }) { Text("Biarkan asli") }
                }
            )
        }
        if (!unlocked) {
            LockScreen(
                onUnlock = {
                    val manager = BiometricManager.from(context)
                    val authenticators = BiometricManager.Authenticators.BIOMETRIC_STRONG or
                        BiometricManager.Authenticators.DEVICE_CREDENTIAL
                    if (manager.canAuthenticate(authenticators) == BiometricManager.BIOMETRIC_SUCCESS) {
                        val prompt = BiometricPrompt(
                            context as FragmentActivity,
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
                onSetupAuthentication = {
                    val authenticators = BiometricManager.Authenticators.BIOMETRIC_STRONG or
                        BiometricManager.Authenticators.DEVICE_CREDENTIAL
                    val setupIntent = if (android.os.Build.VERSION.SDK_INT >= 30) {
                        Intent(android.provider.Settings.ACTION_BIOMETRIC_ENROLL).putExtra(
                            android.provider.Settings.EXTRA_BIOMETRIC_AUTHENTICATORS_ALLOWED, authenticators
                        )
                    } else {
                        Intent(android.provider.Settings.ACTION_SECURITY_SETTINGS)
                    }
                    runCatching { context.startActivity(setupIntent) }
                        .onFailure { message = "Open Android Settings to enroll a fingerprint or set a screen lock." }
                },
                message = message
            )
        } else {
            if (previewNote != null) {
                AlertDialog(
                    onDismissRequest = { previewNote = null },
                    title = { Text(previewNote!!.first) },
                    text = {
                        Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                            Text(previewNote!!.second)
                        }
                    },
                    confirmButton = { TextButton(onClick = { previewNote = null }) { Text("Close") } },
                    properties = DialogProperties(securePolicy = androidx.compose.ui.window.SecureFlagPolicy.SecureOn)
                )
            }
            if (incomingShareUris.isNotEmpty() || !incomingShareText.isNullOrBlank()) {
                val sharedFileCount = incomingShareUris.size
                AlertDialog(
                    onDismissRequest = onShareHandled,
                    title = { Text("Bring into Private Space?") },
                    text = {
                        Text(
                            when {
                                sharedFileCount > 1 -> "$sharedFileCount files were shared with DuoSpace. They will be copied into encrypted storage; originals stay in their source app."
                                sharedFileCount == 1 -> "A file was shared with DuoSpace. It will be copied into encrypted storage; the original stays in the source app."
                                else -> "Shared text will be saved as an encrypted private note."
                            }
                        )
                    },
                    confirmButton = {
                        TextButton(onClick = {
                            val uris = incomingShareUris
                            val sharedText = incomingShareText
                            if (uris.isNotEmpty() || !sharedText.isNullOrBlank()) scope.launch {
                                runCatching {
                                    val importedCount = withContext(Dispatchers.IO) {
                                        if (uris.isNotEmpty()) {
                                            uris.forEach { uri ->
                                                val name = context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                                                    val index = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                                                    if (cursor.moveToFirst() && index >= 0) cursor.getString(index) else "shared-file"
                                                } ?: "shared-file"
                                                val mime = context.contentResolver.getType(uri) ?: "application/octet-stream"
                                                val input = context.contentResolver.openInputStream(uri) ?: error("Cannot read $name")
                                                store.importFile(name, input, mime)
                                            }
                                            uris.size
                                        } else {
                                            store.importFile("Shared note.note", java.io.ByteArrayInputStream(sharedText!!.toByteArray(Charsets.UTF_8)), "text/plain")
                                            0
                                        }
                                    }
                                    entries = withContext(Dispatchers.IO) { store.items() }
                                    message = when {
                                        importedCount > 1 -> "$importedCount shared files encrypted inside your private space"
                                        importedCount == 1 -> "Shared file encrypted inside your private space"
                                        else -> "Shared text saved as an encrypted private note"
                                    }
                                    if (notificationsEnabled) PrivateNotifications.post(context, "Shared content was securely added.")
                                }.onFailure { message = it.message ?: "Could not import shared content" }
                                onShareHandled()
                            }
                        }) { Text("Save privately") }
                    },
                    dismissButton = { TextButton(onClick = onShareHandled) { Text("Not now") } },
                    properties = DialogProperties(securePolicy = androidx.compose.ui.window.SecureFlagPolicy.SecureOn)
                )
            }
            val snackbarHostState = remember { SnackbarHostState() }
            LaunchedEffect(message) { message?.let { snackbarHostState.showSnackbar(it); message = null } }
            Scaffold(
                containerColor = Ink,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                bottomBar = {
                    if (selectedTab != 0 && selectedTab != 4) {
                        NavigationBar(containerColor = Panel) {
                            NavigationBarItem(selectedTab == 1, { selectedTab = 1 },
                                icon = { Icon(Icons.Rounded.Folder, null) }, label = { Text("Vault") })
                            NavigationBarItem(selectedTab == 2, { selectedTab = 2 },
                                icon = { Icon(Icons.Rounded.VpnKey, null) }, label = { Text("VPN") })
                            NavigationBarItem(selectedTab == 3, { selectedTab = 3 },
                                icon = { Icon(Icons.Rounded.Settings, null) }, label = { Text("Settings") })
                        }
                    }
                }
            ) { padding ->
                AnimatedContent(targetState = selectedTab, label = "main-navigation") { tab ->
                    when (tab) {
                    0 -> PrivateLauncherHomeScreen(
                        entries.size, Modifier.padding(padding),
                        onVault = { deleteMode = false; selectedTab = 1 },
                        onDeleteFiles = { deleteMode = true; selectedTab = 1 },
                        onVpn = { selectedTab = 2 },
                        onAddApps = { selectedTab = 4 },
                        favoritePackages = favoritePackages,
                        onLaunchPackage = { packageName ->
                            val launch = context.packageManager.getLaunchIntentForPackage(packageName)
                            if (launch != null) runCatching { context.startActivity(launch) }
                                .onFailure { message = "Aplikasi tidak dapat dibuka di profil ini." }
                            else message = "Aplikasi belum tersedia di Work Profile."
                        },
                        onRemovePackage = { packageName ->
                            favoritePackages.remove(packageName)
                            preferences.edit().putStringSet("launcher_favorites", favoritePackages.toSet()).apply()
                            message = "Shortcut dihapus dari layar DuoSpace"
                        },
                        onImportFiles = { picker.launch(arrayOf("*/*")) },
                        onSettings = { selectedTab = 3 },
                        onExit = {
                            unlocked = false
                            val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            runCatching { context.startActivity(home) }
                        }
                    )
                    4 -> AddAppsScreen(
                        modifier = Modifier.padding(padding),
                        onClose = { selectedTab = 0 },
                        onAddSelected = { packages ->
                            val merged = (favoritePackages + packages).distinct().take(60)
                            favoritePackages.clear()
                            favoritePackages.addAll(merged)
                            preferences.edit().putStringSet("launcher_favorites", merged.toSet()).apply()
                            message = "${packages.size} shortcut aplikasi ditambahkan"
                            selectedTab = 0
                        },
                        onOpenWorkStore = {
                            runCatching {
                                val storeIntent = context.packageManager.getLaunchIntentForPackage("com.android.vending")
                                    ?: Intent(Intent.ACTION_VIEW, Uri.parse("market://search?q="))
                                context.startActivity(storeIntent)
                            }.onFailure { message = "Play Store Work Profile belum tersedia. Buka Play Store di profil kerja untuk memasang aplikasi." }
                        }
                    )
                    1 -> VaultScreen(
                        entries,
                        Modifier.padding(padding),
                        deleteMode = deleteMode,
                        onImport = { picker.launch(arrayOf("*/*")) },
                        onCreateNote = { title, body ->
                            scope.launch {
                                runCatching {
                                    withContext(Dispatchers.IO) {
                                        store.importFile("$title.note", java.io.ByteArrayInputStream(body.toByteArray(Charsets.UTF_8)), "text/plain")
                                    }
                                    entries = withContext(Dispatchers.IO) { store.items() }
                                    message = "Secure note saved"
                                    if (notificationsEnabled) PrivateNotifications.post(context, "A private note was saved.")
                                }.onFailure { message = it.message ?: "Could not save note" }
                            }
                        },
                        onDelete = { id ->
                            scope.launch {
                                withContext(Dispatchers.IO) { store.deleteFile(id) }
                                entries = withContext(Dispatchers.IO) { store.items() }
                            }
                        },
                        onOpen = { entry ->
                            deleteMode = false
                            if (entry.mimeType == "text/plain" && entry.name.endsWith(".note")) {
                                scope.launch {
                                    runCatching {
                                        val noteText = withContext(Dispatchers.IO) {
                                            store.readFile(entry.id).toString(Charsets.UTF_8)
                                        }
                                        previewNote = entry.name.removeSuffix(".note") to noteText
                                    }.onFailure { message = it.message ?: "Could not open note" }
                                }
                            } else {
                                pendingExportId = entry.id
                                exportLauncher.launch(entry.name)
                            }
                        })
                    2 -> VpnScreen(
                        Modifier.padding(padding),
                        configured = vpnConfigured,
                        connected = vpnConnected,
                        busy = vpnBusy,
                        message = vpnMessage,
                        onImport = { vpnPicker.launch(arrayOf("application/octet-stream", "text/plain", "*/*")) },
                        onConnect = {
                            val consentIntent = VpnService.prepare(context)
                            if (consentIntent != null) vpnConsent.launch(consentIntent) else connectVpn()
                        },
                        onDisconnect = { disconnectVpn() }
                    )
                    else -> DuoSpaceSettingsScreen(
                        Modifier.padding(padding),
                        profileSupported = profileController.isSupported(),
                        profileOwner = profileOwner,
                        profileCanProvision = profileController.isProfileProvisioningAllowed(),
                        onSetupProfile = {
                            runCatching { profileSetupLauncher.launch(profileController.provisioningIntent()) }
                                .onFailure { message = it.message ?: "Cannot start Work Profile setup" }
                        },
                        onCreateBackup = { passphrase ->
                            pendingBackupPassphrase = passphrase
                            backupCreateLauncher.launch("DuoSpace-backup.dsb")
                        },
                        onRestoreBackup = { passphrase ->
                            pendingBackupPassphrase = passphrase
                            backupRestoreLauncher.launch(arrayOf("application/vnd.duospace.backup", "application/octet-stream", "*/*"))
                        },
                        notificationsEnabled = notificationsEnabled,
                        lockTimeoutMs = lockTimeoutMs,
                        onLockTimeoutChange = { timeout ->
                            lockTimeoutMs = timeout
                            preferences.edit().putLong("lock_timeout_ms", timeout).apply()
                        },
                        onNotificationsToggle = { enabled ->
                            if (enabled && android.os.Build.VERSION.SDK_INT >= 33) {
                                notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                notificationsEnabled = enabled
                                preferences.edit().putBoolean("private_notifications", enabled).apply()
                            }
                        },
                        onLock = { previewNote = null; backgroundedAtMs = null; unlocked = false }
                    )
                    }
                }
            }
        }
    }
}

@Composable
private fun LockScreen(onUnlock: () -> Unit, onSetupAuthentication: () -> Unit, message: String?) {
    Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)
        .background(Brush.verticalGradient(listOf(Color(0xFF25213D), Ink)))) {
        Column(
            Modifier.align(Alignment.Center).padding(30.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(Modifier.size(88.dp).background(Purple.copy(alpha = .16f), CircleShape),
                contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Lock, null, tint = Purple, modifier = Modifier.size(42.dp))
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
            Spacer(Modifier.height(10.dp))
            TextButton(onClick = onSetupAuthentication) { Text("Set up fingerprint or screen lock") }
            Spacer(Modifier.height(12.dp))
            Text("Protected by your device authentication", color = Muted, fontSize = 12.sp)
        }
    }
}

@Composable
private fun HomeScreen(count: Int, modifier: Modifier, onVault: () -> Unit, onVpn: () -> Unit) {
    Column(modifier.fillMaxSize().padding(horizontal = 22.dp)) {
        Spacer(Modifier.height(20.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(SimpleDateFormat("EEEE, d MMMM", Locale.getDefault()).format(Date()),
                    color = Muted, fontSize = 13.sp)
                Text("Your private space", fontSize = 27.sp, fontWeight = FontWeight.Bold)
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
                Text("A space of\nyour own.", color = Color.White, fontSize = 25.sp,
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
            HomeTile("Private vault", "$count files", Icons.Rounded.Folder, Modifier.weight(1f), onVault)
            HomeTile("Private VPN", "WireGuard tunnel", Icons.Rounded.Shield, Modifier.weight(1f), onVpn)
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
        Text("Private files and notes, kept inside protected app storage.",
            color = Muted, fontSize = 11.sp, lineHeight = 16.sp)
    }
}

@Composable
private fun HomeTile(title: String, subtitle: String, icon: androidx.compose.ui.graphics.vector.ImageVector,
                     modifier: Modifier, onClick: () -> Unit) {
    Column(modifier.animateContentSize().height(116.dp).background(Panel, RoundedCornerShape(20.dp))
        .clickable(onClick = onClick).padding(15.dp), verticalArrangement = Arrangement.SpaceBetween) {
        Icon(icon, null, tint = Purple, modifier = Modifier.size(24.dp))
        Column {
            Text(title, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            Text(subtitle, color = Muted, fontSize = 11.sp)
        }
    }
}

@Composable
private fun VaultScreen(
    entries: List<VaultEntry>,
    modifier: Modifier,
    deleteMode: Boolean,
    onImport: () -> Unit,
    onCreateNote: (String, String) -> Unit,
    onDelete: (String) -> Unit,
    onOpen: (VaultEntry) -> Unit
) {
    var showNoteDialog by remember { mutableStateOf(false) }
    var noteTitle by remember { mutableStateOf("") }
    var noteBody by remember { mutableStateOf("") }
    var searchQuery by remember { mutableStateOf("") }
    var pendingDelete by remember { mutableStateOf<VaultEntry?>(null) }
    val visibleEntries = entries.filter { it.name.contains(searchQuery, ignoreCase = true) }
    Column(modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        Spacer(Modifier.height(20.dp))
        Text(if (deleteMode) "Hapus file" else "Private vault", fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Text(if (deleteMode) "Pilih ikon tempat sampah pada file yang ingin dihapus." else "Encrypted files stored only inside DuoSpace", color = Muted, fontSize = 13.sp)
        Spacer(Modifier.height(20.dp))
        if (!deleteMode) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(onClick = onImport, modifier = Modifier.weight(1f).height(50.dp),
                    shape = RoundedCornerShape(15.dp)) {
                    Icon(Icons.Rounded.FileOpen, null)
                    Spacer(Modifier.width(6.dp))
                    Text("Import")
                }
                OutlinedButton(onClick = { showNoteDialog = true },
                    modifier = Modifier.weight(1f).height(50.dp), shape = RoundedCornerShape(15.dp)) {
                    Icon(Icons.Rounded.NoteAdd, null)
                    Spacer(Modifier.width(6.dp))
                    Text("New note")
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        if (entries.isNotEmpty()) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                placeholder = { Text("Search private files") },
                leadingIcon = { Icon(Icons.Rounded.Search, null) },
                shape = RoundedCornerShape(15.dp)
            )
            Spacer(Modifier.height(12.dp))
        }
        if (entries.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Rounded.FolderOpen, null, tint = Muted, modifier = Modifier.size(48.dp))
                    Spacer(Modifier.height(12.dp))
                    Text("Your vault is empty", fontWeight = FontWeight.SemiBold)
                    Text("Import a file to keep it private", color = Muted, fontSize = 12.sp)
                }
            }
        } else {
            if (visibleEntries.isEmpty()) {
                Box(Modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) {
                    Text("No matching private files", color = Muted)
                }
            } else LazyColumn(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                items(visibleEntries, key = { it.id }) { entry ->
                    Row(Modifier.fillMaxWidth().animateContentSize().background(Panel, RoundedCornerShape(16.dp))
                        .clickable(enabled = !deleteMode) { onOpen(entry) }.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.InsertDriveFile, null, tint = Purple)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(entry.name, fontWeight = FontWeight.Medium, maxLines = 1)
                            Text(entry.readableSize, color = Muted, fontSize = 11.sp)
                        }
                        IconButton(onClick = { pendingDelete = entry }) {
                            Icon(Icons.Rounded.DeleteOutline, null, tint = if (deleteMode) Color(0xFFFF8A80) else Muted)
                        }
                    }
                }
            }
        }
    }
    if (pendingDelete != null) {
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Hapus file?") },
            text = { Text("${pendingDelete!!.name} akan dihapus permanen dari vault DuoSpace. Tindakan ini tidak dapat dibatalkan.") },
            confirmButton = {
                TextButton(onClick = {
                    val target = pendingDelete!!
                    pendingDelete = null
                    onDelete(target.id)
                }) { Text("Hapus", color = Color(0xFFFF8A80)) }
            },
            dismissButton = { TextButton(onClick = { pendingDelete = null }) { Text("Batal") } }
        )
    }
    if (showNoteDialog) {
        AlertDialog(
            onDismissRequest = { showNoteDialog = false },
            title = { Text("New secure note") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = noteTitle,
                        onValueChange = { noteTitle = it.take(80) },
                        label = { Text("Note title") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = noteBody,
                        onValueChange = { noteBody = it.take(20000) },
                        label = { Text("Private note") },
                        minLines = 4,
                        maxLines = 8
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = noteTitle.isNotBlank() && noteBody.isNotBlank(),
                    onClick = {
                        onCreateNote(noteTitle.trim(), noteBody)
                        noteTitle = ""
                        noteBody = ""
                        showNoteDialog = false
                    }
                ) { Text("Save encrypted") }
            },
            dismissButton = {
                TextButton(onClick = { showNoteDialog = false }) { Text("Cancel") }
            }
        )
    }
}


@Composable
private fun VpnScreen(
    modifier: Modifier,
    configured: Boolean,
    connected: Boolean,
    busy: Boolean,
    message: String,
    onImport: () -> Unit,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit
) {
    Column(modifier.fillMaxSize().padding(22.dp)) {
        Spacer(Modifier.height(20.dp))
        Text("Private VPN", fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Text("Encrypted WireGuard connection", color = Muted, fontSize = 13.sp)
        Spacer(Modifier.height(24.dp))
        Box(
            Modifier.fillMaxWidth().background(
                Brush.linearGradient(listOf(Color(0xFF292642), Color(0xFF1C2635))),
                RoundedCornerShape(24.dp)
            ).padding(22.dp)
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                Box(
                    Modifier.size(88.dp).background(
                        (if (connected) Color(0xFF3BD49A) else Purple).copy(alpha = .14f),
                        CircleShape
                    ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Shield, null,
                        tint = if (connected) Color(0xFF3BD49A) else Purple,
                        modifier = Modifier.size(44.dp))
                }
                Spacer(Modifier.height(16.dp))
                Text(if (connected) "Protected connection" else "Your connection, private",
                    fontWeight = FontWeight.Bold, fontSize = 19.sp)
                Spacer(Modifier.height(6.dp))
                Text(
                    if (connected) "WireGuard tunnel is active" else "Connect through a WireGuard server",
                    color = Muted, fontSize = 12.sp
                )
                Spacer(Modifier.height(18.dp))
                Text(
                    if (connected) "CONNECTED" else if (configured) "CONFIG READY" else "NOT CONFIGURED",
                    color = if (connected) Color(0xFF3BD49A) else Muted,
                    fontSize = 11.sp, letterSpacing = 1.4.sp, fontWeight = FontWeight.Bold
                )
            }
        }
        Spacer(Modifier.height(18.dp))
        Text(message, color = Muted, fontSize = 13.sp, lineHeight = 19.sp)
        Spacer(Modifier.height(18.dp))
        OutlinedButton(
            onClick = onImport,
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = RoundedCornerShape(16.dp)
        ) {
            Icon(Icons.Rounded.FileOpen, null)
            Spacer(Modifier.width(8.dp))
            Text(if (configured) "Replace WireGuard configuration" else "Import WireGuard .conf")
        }
        Spacer(Modifier.height(10.dp))
        Button(
            onClick = if (connected) onDisconnect else onConnect,
            enabled = configured && !busy,
            modifier = Modifier.fillMaxWidth().height(54.dp),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (connected) Color(0xFF9B4B55) else Purple
            )
        ) {
            if (busy) CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
            else Icon(if (connected) Icons.Rounded.PowerSettingsNew else Icons.Rounded.Lock, null)
            Spacer(Modifier.width(8.dp))
            Text(if (busy) "Please wait…" else if (connected) "Disconnect VPN" else "Connect VPN")
        }
        Spacer(Modifier.height(18.dp))
        Text(
            "DuoSpace supports standard WireGuard split-tunnel and full-tunnel profiles. It is a VPN client, not a VPN server. Traffic routed through a VPN endpoint is visible to that endpoint operator, so use a server you trust.",
            color = Muted, fontSize = 11.sp, lineHeight = 16.sp
        )
    }
}
