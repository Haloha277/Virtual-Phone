package com.duospace

import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val LauncherGreen = Color(0xFF35A875)
private val LauncherMuted = Color(0xFFB8C7BF)
private val PickerBackground = Color(0xFF080808)
private val PickerRow = Color(0xFF202020)

@Composable
fun PrivateLauncherHomeScreen(
    count: Int,
    modifier: Modifier,
    onVault: () -> Unit,
    onDeleteFiles: () -> Unit,
    onVpn: () -> Unit,
    onAddApps: () -> Unit,
    favoritePackages: List<String>,
    onLaunchPackage: (String) -> Unit,
    onRemovePackage: (String) -> Unit,
    onImportFiles: () -> Unit,
    onSettings: () -> Unit,
    onExit: () -> Unit
) {
    var now by remember { mutableStateOf(Date()) }
    LaunchedEffect(Unit) {
        while (true) {
            kotlinx.coroutines.delay(30_000)
            now = Date()
        }
    }
    val time = SimpleDateFormat("HH.mm", Locale.getDefault()).format(now)
    val date = SimpleDateFormat("EEE, d MMM", Locale("id", "ID")).format(now)
    Box(
        modifier.fillMaxSize().background(
            Brush.linearGradient(listOf(Color(0xFF168B62), Color(0xFF43BD7D), Color(0xFF092C20)))
        )
    ) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 22.dp)) {
            Spacer(Modifier.height(18.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onExit, colors = ButtonDefaults.textButtonColors(contentColor = Color.White)) {
                    Text("Keluar", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            Spacer(Modifier.height(132.dp))
            Text(time, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center,
                color = Color.White, fontSize = 66.sp, fontWeight = FontWeight.Light, letterSpacing = (-2).sp)
            Text(date, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center,
                color = Color.White, fontSize = 17.sp)
            Spacer(Modifier.height(72.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                LauncherAction("Pindahkan", "file", Icons.Rounded.FileOpen, Modifier.weight(1f), onImportFiles)
                LauncherAction("Hapus", "file", Icons.Rounded.DeleteOutline, Modifier.weight(1f), onDeleteFiles)
            }
            Spacer(Modifier.height(38.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                LauncherApp("+", "Tambah", true, onAddApps)
                LauncherApp("▣", "Vault", false, onVault)
                LauncherApp("◉", "VPN", false, onVpn)
                LauncherApp("⚙", "Pengaturan", false, onSettings)
            }
            Spacer(Modifier.height(30.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(28.dp)) {
                LauncherApp("▤", "Catatan", false, onVault)
                LauncherApp("◈", "File", false, onVault)
            }
            if (favoritePackages.isNotEmpty()) {
                Spacer(Modifier.height(26.dp))
                Text("Aplikasi ruang pribadi", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(12.dp))
                favoritePackages.chunked(4).forEach { rowPackages ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        rowPackages.forEach { packageName ->
                            FavoritePackageShortcut(packageName, onLaunchPackage, onRemovePackage)
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                }
            }
            Spacer(Modifier.height(30.dp))
            Text("$count file tersimpan di ruang pribadi", color = Color.White.copy(alpha = .72f), fontSize = 12.sp)
            Spacer(Modifier.height(32.dp))
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FavoritePackageShortcut(packageName: String, onLaunch: (String) -> Unit, onRemove: (String) -> Unit) {
    val context = LocalContext.current
    val app = remember(packageName) {
        runCatching {
            val info = context.packageManager.getApplicationInfo(packageName, 0)
            Triple(context.packageManager.getApplicationLabel(info).toString(),
                context.packageManager.getApplicationIcon(info), context.packageManager.getLaunchIntentForPackage(packageName) != null)
        }.getOrNull()
    }
    if (app != null) {
        Column(Modifier.width(66.dp).combinedClickable(enabled = app.third, onClick = { onLaunch(packageName) }, onLongClick = { onRemove(packageName) }),
            horizontalAlignment = Alignment.CenterHorizontally) {
            Image(app.second.toBitmap(96, 96).asImageBitmap(), contentDescription = app.first, modifier = Modifier.size(58.dp))
            Spacer(Modifier.height(6.dp))
            Text(app.first, color = Color.White, fontSize = 10.sp, maxLines = 1)
        }
    }
}

@Composable
private fun LauncherAction(
    title: String, subtitle: String, icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier, onClick: () -> Unit
) {
    Row(modifier.height(76.dp).background(Color.White, RoundedCornerShape(19.dp))
        .clickable(onClick = onClick).padding(horizontal = 13.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, color = Color(0xFF26332C), fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = Color(0xFF63736A), fontSize = 12.sp)
        }
        Icon(icon, null, tint = LauncherGreen)
    }
}

@Composable
private fun LauncherApp(symbol: String, label: String, isAdd: Boolean, onClick: () -> Unit) {
    Column(Modifier.width(66.dp).clickable(onClick = onClick), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(66.dp).background(
            if (isAdd) Color(0xFF43B982).copy(alpha = .85f) else Color.White.copy(alpha = .95f),
            RoundedCornerShape(19.dp)), contentAlignment = Alignment.Center) {
            Text(symbol, color = if (isAdd) Color.White else Color(0xFF238B66),
                fontSize = if (isAdd) 36.sp else 29.sp, fontWeight = FontWeight.Light)
        }
        Spacer(Modifier.height(7.dp))
        Text(label, color = Color.White, fontSize = 11.sp, maxLines = 1)
    }
}

private data class PickerApp(val label: String, val packageName: String, val icon: Drawable)

@Suppress("DEPRECATION")
@Composable
fun AddAppsScreen(
    modifier: Modifier,
    onClose: () -> Unit,
    onAddSelected: (List<String>) -> Unit,
    onOpenWorkStore: () -> Unit
) {
    val context = LocalContext.current
    val packageManager = context.packageManager
    val apps = remember {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        packageManager.queryIntentActivities(intent, PackageManager.MATCH_ALL)
            .mapNotNull { info ->
                val packageName = info.activityInfo?.packageName ?: return@mapNotNull null
                if (packageName == context.packageName) return@mapNotNull null
                PickerApp(info.loadLabel(packageManager).toString(), packageName, info.loadIcon(packageManager))
            }
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase(Locale.getDefault()) }
    }
    var query by remember { mutableStateOf("") }
    val selected = remember { mutableStateListOf<String>() }
    val visible = apps.filter { it.label.contains(query, true) || it.packageName.contains(query, true) }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    Column(modifier.fillMaxSize().background(PickerBackground).padding(horizontal = 16.dp)) {
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onClose, modifier = Modifier.background(Color(0xFF333333), CircleShape)) {
                Icon(Icons.Rounded.Close, "Tutup", tint = Color.White)
            }
            Text("Tambah aplikasi", modifier = Modifier.weight(1f), textAlign = TextAlign.Center,
                color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
            IconButton(onClick = { if (visible.isNotEmpty()) selected.addAll(visible.map { it.packageName }.filterNot { it in selected }) },
                modifier = Modifier.background(Color(0xFF333333), CircleShape)) {
                Icon(Icons.Rounded.SelectAll, "Pilih semua", tint = Color.White)
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth().height(48.dp).background(Color(0xFF393939), CircleShape).padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Search, null, tint = Color.LightGray)
            Spacer(Modifier.width(10.dp))
            BasicTextField(value = query, onValueChange = { query = it }, singleLine = true,
                modifier = Modifier.weight(1f), textStyle = androidx.compose.ui.text.TextStyle(color = Color.White, fontSize = 15.sp),
                decorationBox = { inner -> if (query.isEmpty()) Text("Cari", color = Color.LightGray); inner() })
            if (query.isNotEmpty()) IconButton(onClick = { query = "" }) { Icon(Icons.Rounded.Clear, null, tint = Color.White) }
        }
        Spacer(Modifier.height(24.dp))
        Text("Daftar ini hanya menampilkan aplikasi yang tersedia pada profil Android tempat DuoSpace sedang berjalan. Memilih aplikasi membuat shortcut, bukan menyalin aplikasi atau datanya ke profil lain. Untuk instalasi terpisah, buka Play Store dari Work Profile.",
            color = Color(0xFF9B9B9B), fontSize = 12.sp, lineHeight = 17.sp)
        Spacer(Modifier.height(16.dp))
        Row(Modifier.weight(1f)) {
            LazyColumn(state = listState, modifier = Modifier.weight(1f).background(PickerRow, RoundedCornerShape(18.dp))) {
                items(visible, key = { it.packageName }) { app ->
                    val checked = app.packageName in selected
                    Row(Modifier.fillMaxWidth().clickable {
                        if (checked) selected.remove(app.packageName) else selected.add(app.packageName)
                    }.padding(horizontal = 14.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
                        Image(app.icon.toBitmap(72, 72).asImageBitmap(), contentDescription = app.label, modifier = Modifier.size(38.dp))
                        Spacer(Modifier.width(13.dp))
                        Text(app.label, modifier = Modifier.weight(1f), color = Color.White, fontSize = 15.sp, maxLines = 1)
                        Checkbox(checked = checked, onCheckedChange = { value ->
                            if (value) selected.add(app.packageName) else selected.remove(app.packageName)
                        }, colors = CheckboxDefaults.colors(checkedColor = Color(0xFF52B788), uncheckedColor = Color.Gray))
                    }
                    HorizontalDivider(color = Color.White.copy(alpha = .07f))
                }
            }
            Spacer(Modifier.width(7.dp))
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.SpaceEvenly) {
                ("#ABCDEFGHIJKLMNOPQRSTUVWXYZ").forEach { letter ->
                    Text(letter.toString(), color = Color.LightGray, fontSize = 10.sp,
                        modifier = Modifier.clickable {
                            val index = visible.indexOfFirst { it.label.startsWith(letter, true) }
                            if (index >= 0) scope.launch { listState.animateScrollToItem(index) }
                        }.padding(vertical = 1.dp))
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Button(onClick = { onAddSelected(selected.toList()) }, enabled = selected.isNotEmpty(),
            modifier = Modifier.fillMaxWidth().height(50.dp), shape = RoundedCornerShape(14.dp)) {
            Text("Tambahkan shortcut (${selected.size})")
        }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(onClick = onOpenWorkStore, modifier = Modifier.fillMaxWidth().height(46.dp),
            shape = RoundedCornerShape(14.dp), colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)) {
            Icon(Icons.Rounded.Shop, null)
            Spacer(Modifier.width(8.dp))
            Text("Buka Play Store Work Profile")
        }
        Spacer(Modifier.height(10.dp))
    }
}
