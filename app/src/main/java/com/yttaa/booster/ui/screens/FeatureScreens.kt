package com.yttaa.booster.ui.screens

import android.app.ActivityManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.drawable.Drawable
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.MediaStore
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yttaa.booster.BuildConfig
import com.yttaa.booster.core.access.AccessBackend
import com.yttaa.booster.core.access.DualAccessManager
import com.yttaa.booster.core.system.BoostNotificationHelper
import com.yttaa.booster.core.system.PersistentStore
import com.yttaa.booster.core.system.YttaKeepAliveService
import com.yttaa.booster.ui.theme.GlassCard
import com.yttaa.booster.ui.theme.NeonGradientButton
import com.yttaa.booster.ui.theme.StatusPill
import com.yttaa.booster.ui.theme.YttaElectricViolet
import com.yttaa.booster.ui.theme.YttaError
import com.yttaa.booster.ui.theme.YttaNeonBlue
import com.yttaa.booster.ui.theme.YttaSuccess
import com.yttaa.booster.ui.theme.YttaTextPrimary
import com.yttaa.booster.ui.theme.YttaTextSecondary
import com.yttaa.booster.ui.theme.YttaWarning
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

private const val PREF_GAME_PROFILES = "ytta_game_profiles"
private const val KEY_SELECTED_GAMES = "selected_games"
private val CardDarkFill = Color(0xD90B0618)

private data class SimpleAppInfo(val label: String, val packageName: String)

private data class GameBoostProfile(
    val gameMode: String = "performance",
    val targetFps: Int = 60,
    val downscale: String = "off",
    val animScale: String = "0.5",
    val pointerSpeed: Int = 0,
    val killBgOnLaunch: Boolean = true,
    val clearCacheOnLaunch: Boolean = false,
    val enableDnd: Boolean = false,
    val lockBrightness: Boolean = false,
    val freezePresetOnLaunch: Boolean = false
) {
    fun toJson(): String = JSONObject()
        .put("gameMode", gameMode)
        .put("targetFps", targetFps)
        .put("downscale", downscale)
        .put("animScale", animScale)
        .put("pointerSpeed", pointerSpeed)
        .put("killBgOnLaunch", killBgOnLaunch)
        .put("clearCacheOnLaunch", clearCacheOnLaunch)
        .put("enableDnd", enableDnd)
        .put("lockBrightness", lockBrightness)
        .put("freezePresetOnLaunch", freezePresetOnLaunch)
        .toString()

    fun summary(): String {
        val fpsLabel = if (targetFps == 0) "Auto Hz" else "$targetFps Hz"
        val extras = buildList {
            if (downscale != "off") add("GPU ${downscale}x")
            if (killBgOnLaunch) add("RAM")
            if (clearCacheOnLaunch) add("Cache")
            if (enableDnd) add("DND")
            if (lockBrightness) add("Lock Bright")
            if (freezePresetOnLaunch) add("Freeze Preset")
        }.joinToString(" • ")
        return buildString {
            append("${gameMode.uppercase()} • $fpsLabel • Anim ${animScale}x")
            if (extras.isNotEmpty()) append(" • $extras")
        }
    }

    companion object {
        fun fromJson(raw: String?): GameBoostProfile {
            if (raw.isNullOrBlank()) return GameBoostProfile()
            return try {
                val obj = JSONObject(raw)
                GameBoostProfile(
                    gameMode = obj.optString("gameMode", "performance"),
                    targetFps = obj.optInt("targetFps", 60),
                    downscale = obj.optString("downscale", "off"),
                    animScale = obj.optString("animScale", "0.5"),
                    pointerSpeed = obj.optInt("pointerSpeed", 0),
                    killBgOnLaunch = obj.optBoolean("killBgOnLaunch", true),
                    clearCacheOnLaunch = obj.optBoolean("clearCacheOnLaunch", false),
                    enableDnd = obj.optBoolean("enableDnd", false),
                    lockBrightness = obj.optBoolean("lockBrightness", false),
                    freezePresetOnLaunch = obj.optBoolean("freezePresetOnLaunch", false)
                )
            } catch (_: Throwable) {
                GameBoostProfile()
            }
        }
    }
}

private fun loadAppIconBitmap(context: Context, pkg: String): ImageBitmap? = try {
    val drawable: Drawable = context.packageManager.getApplicationIcon(pkg)
    val w = drawable.intrinsicWidth.takeIf { it > 0 } ?: 96
    val h = drawable.intrinsicHeight.takeIf { it > 0 } ?: 96
    val bmp = Bitmap.createBitmap(w.coerceAtMost(128), h.coerceAtMost(128), Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(bmp)
    drawable.setBounds(0, 0, canvas.width, canvas.height)
    drawable.draw(canvas)
    bmp.asImageBitmap()
} catch (_: Throwable) {
    null
}

@Composable
private fun AppIcon(packageName: String, sizeDp: Int = 40) {
    val context = LocalContext.current
    val icon = remember(packageName) { loadAppIconBitmap(context, packageName) }
    if (icon != null) {
        Image(bitmap = icon, contentDescription = packageName, modifier = Modifier.size(sizeDp.dp).clip(RoundedCornerShape(10.dp)))
    } else {
        Spacer(modifier = Modifier.size(sizeDp.dp))
    }
}

private fun loadSelectedGames(context: Context): Set<String> =
    context.getSharedPreferences(PREF_GAME_PROFILES, Context.MODE_PRIVATE)
        .getStringSet(KEY_SELECTED_GAMES, emptySet())?.toSet() ?: emptySet()

private fun saveSelectedGames(context: Context, pkgs: Set<String>) {
    context.getSharedPreferences(PREF_GAME_PROFILES, Context.MODE_PRIVATE)
        .edit().putStringSet(KEY_SELECTED_GAMES, pkgs).apply()
}

private fun loadGameProfile(context: Context, pkg: String): GameBoostProfile {
    val raw = context.getSharedPreferences(PREF_GAME_PROFILES, Context.MODE_PRIVATE)
        .getString("profile_$pkg", null)
    return GameBoostProfile.fromJson(raw)
}

private fun saveGameProfile(context: Context, pkg: String, profile: GameBoostProfile) {
    context.getSharedPreferences(PREF_GAME_PROFILES, Context.MODE_PRIVATE)
        .edit().putString("profile_$pkg", profile.toJson()).apply()
}

private fun loadUserApps(context: Context): List<SimpleAppInfo> {
    val pm = context.packageManager
    return pm.getInstalledApplications(0)
        .filter { (it.flags and ApplicationInfo.FLAG_SYSTEM) == 0 && it.packageName != context.packageName }
        .map { SimpleAppInfo(pm.getApplicationLabel(it).toString(), it.packageName) }
        .sortedBy { it.label.lowercase() }
}

private fun isAppSuspended(context: Context, pkg: String): Boolean = try {
    (context.packageManager.getApplicationInfo(pkg, 0).flags and ApplicationInfo.FLAG_SUSPENDED) != 0
} catch (_: Throwable) {
    false
}

private fun toast(context: Context, msg: String) {
    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
}

private fun readAvailRamBytes(context: Context): Pair<Long, Long> {
    val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
    val mem = ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }
    return mem.availMem to mem.totalMem
}

private fun readFreeStorageBytes(): Long = StatFs(Environment.getDataDirectory().path).availableBytes

private fun snapshotSettingsIfNeeded(context: Context) {
    val keys = listOf(
        "window_animation_scale" to "settings get global window_animation_scale",
        "transition_animation_scale" to "settings get global transition_animation_scale",
        "animator_duration_scale" to "settings get global animator_duration_scale",
        "min_refresh_rate" to "settings get system min_refresh_rate",
        "peak_refresh_rate" to "settings get system peak_refresh_rate",
        "pointer_speed" to "settings get system pointer_speed"
    )
    for ((k, cmd) in keys) {
        val r = DualAccessManager.exec(cmd)
        if (r.success && r.stdout.isNotBlank() && r.stdout != "null") {
            PersistentStore.saveSnapshot(context, k, r.stdout)
        }
    }
}

private fun saveLogToDownloads(context: Context, text: String): String? = try {
    val fileName = "YTTA_Log_${System.currentTimeMillis()}.txt"
    val values = ContentValues().apply {
        put(MediaStore.Downloads.DISPLAY_NAME, fileName)
        put(MediaStore.Downloads.MIME_TYPE, "text/plain")
        put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
    }
    val uri = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return null
    context.contentResolver.openOutputStream(uri)?.use { it.write(text.toByteArray()) }
    fileName
} catch (_: Throwable) {
    null
}

@Composable
private fun DoneCheckBanner(visible: Boolean, text: String) {
    AnimatedVisibility(visible = visible, enter = fadeIn(tween(250)), exit = fadeOut(tween(300))) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 4.dp)) {
            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = YttaSuccess, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(text, color = YttaSuccess, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun GamesScreen() {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val allApps = remember { loadUserApps(context) }
    val active = DualAccessManager.activeBackend()

    var selectedPackages by remember { mutableStateOf(loadSelectedGames(context)) }
    val profiles = remember {
        mutableStateMapOf<String, GameBoostProfile>().apply {
            selectedPackages.forEach { pkg -> put(pkg, loadGameProfile(context, pkg)) }
        }
    }
    val appState = remember { mutableStateMapOf<String, String>() }
    var showPicker by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var editingApp by remember { mutableStateOf<SimpleAppInfo?>(null) }
    var deletingApp by remember { mutableStateOf<SimpleAppInfo?>(null) }

    val addedApps = remember(selectedPackages, allApps) {
        allApps.filter { it.packageName in selectedPackages }
    }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("GAME MANAGER", color = YttaNeonBlue, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
            StatusPill("Game", "${addedApps.size}", if (addedApps.isNotEmpty()) YttaSuccess else YttaWarning)
        }

        NeonGradientButton(text = "+ TAMBAH / KELOLA GAME", onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            showPicker = true
        })

        if (addedApps.isEmpty()) {
            GlassCard(fillColor = CardDarkFill) {
                Text("Belum ada game di daftar.", color = YttaTextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(4.dp))
                Text("Tekan '+ TAMBAH / KELOLA GAME' untuk memilih game dan mengatur setting booster khususnya.", color = YttaTextSecondary, fontSize = 12.sp)
            }
        } else {
            addedApps.forEach { app ->
                val profile = profiles[app.packageName] ?: loadGameProfile(context, app.packageName)
                val st = appState[app.packageName]
                val pillColor by animateColorAsState(
                    targetValue = when (st) {
                        "SIAP", "OK" -> YttaSuccess
                        "Boost...", "Compile..." -> YttaNeonBlue
                        else -> YttaWarning
                    },
                    animationSpec = tween(260), label = "game_pill"
                )
                GlassCard(fillColor = CardDarkFill) {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        AppIcon(app.packageName, 42)
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(app.label, color = YttaTextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            Text(app.packageName, color = YttaTextSecondary, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                        }
                        AnimatedVisibility(visible = st != null, enter = fadeIn(), exit = fadeOut()) {
                            StatusPill("Status", st ?: "", pillColor)
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(profile.summary(), color = YttaNeonBlue, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                if (active == AccessBackend.NONE) {
                                    context.packageManager.getLaunchIntentForPackage(app.packageName)?.let { context.startActivity(it) }
                                        ?: toast(context, "Aplikasi tidak bisa dibuka")
                                    return@OutlinedButton
                                }
                                appState[app.packageName] = "Boost..."
                                toast(context, "Menerapkan profil ${app.label}...")
                                scope.launch(Dispatchers.IO) {
                                    snapshotSettingsIfNeeded(context)
                                    if (profile.clearCacheOnLaunch) DualAccessManager.exec("pm trim-caches 999999999999")
                                    if (profile.killBgOnLaunch) DualAccessManager.exec("am kill-all")
                                    if (profile.freezePresetOnLaunch) {
                                        PersistentStore.getPresetFreeze(context).forEach { pkg ->
                                            if (pkg != app.packageName) DualAccessManager.exec("pm suspend $pkg")
                                        }
                                    }
                                    if (profile.enableDnd) {
                                        DualAccessManager.exec("cmd notification set_dnd priority")
                                        PersistentStore.setDndChanged(context, true)
                                    }
                                    if (profile.lockBrightness) {
                                        val prev = DualAccessManager.exec("settings get system screen_brightness_mode")
                                        if (prev.success && prev.stdout.isNotBlank()) PersistentStore.setLastBrightnessMode(context, prev.stdout)
                                        DualAccessManager.exec("settings put system screen_brightness_mode 0")
                                    }
                                    DualAccessManager.exec("settings put global window_animation_scale ${profile.animScale}")
                                    DualAccessManager.exec("settings put global transition_animation_scale ${profile.animScale}")
                                    DualAccessManager.exec("settings put global animator_duration_scale ${profile.animScale}")
                                    DualAccessManager.exec("settings put system pointer_speed ${profile.pointerSpeed}")
                                    if (profile.targetFps > 0) {
                                        DualAccessManager.exec("settings put system min_refresh_rate ${profile.targetFps}")
                                        DualAccessManager.exec("settings put system peak_refresh_rate ${profile.targetFps}")
                                    }
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                        DualAccessManager.exec("cmd game mode ${profile.gameMode} ${app.packageName}")
                                        if (profile.targetFps > 0 || profile.downscale != "off") {
                                            val fpsFlag = if (profile.targetFps > 0) " --fps ${profile.targetFps}" else ""
                                            val downFlag = if (profile.downscale != "off") " --downscale ${profile.downscale}" else ""
                                            DualAccessManager.exec("cmd game set --mode 2$fpsFlag$downFlag ${app.packageName}")
                                        }
                                    }
                                    BoostNotificationHelper.showBoostActive(context, app.label)
                                    withContext(Dispatchers.Main) {
                                        appState[app.packageName] = "SIAP"
                                        toast(context, "Boost ${app.label} aktif, membuka game...")
                                        context.packageManager.getLaunchIntentForPackage(app.packageName)?.let { context.startActivity(it) }
                                    }
                                }
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            modifier = Modifier.weight(1.2f).height(36.dp)
                        ) { Text("Boost & Main", color = YttaNeonBlue, fontSize = 11.sp, fontWeight = FontWeight.Bold) }

                        OutlinedButton(
                            onClick = { editingApp = app },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            modifier = Modifier.weight(0.85f).height(36.dp)
                        ) { Text("Setting", color = YttaTextPrimary, fontSize = 11.sp) }

                        OutlinedButton(
                            onClick = { deletingApp = app },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            modifier = Modifier.weight(0.75f).height(36.dp)
                        ) { Text("Hapus", color = YttaError, fontSize = 11.sp) }
                    }
                }
            }
        }
    }

    deletingApp?.let { target ->
        AlertDialog(
            onDismissRequest = { deletingApp = null },
            containerColor = Color(0xFF120A24),
            title = { Text("Hapus dari Daftar?", color = YttaNeonBlue, fontWeight = FontWeight.Bold) },
            text = { Text("${target.label} akan dihapus dari Game Manager (aplikasinya tidak di-uninstall).", color = YttaTextSecondary, fontSize = 13.sp) },
            confirmButton = {
                TextButton(onClick = {
                    val updated = selectedPackages - target.packageName
                    selectedPackages = updated
                    saveSelectedGames(context, updated)
                    toast(context, "${target.label} dihapus dari daftar")
                    deletingApp = null
                }) { Text("Ya, Hapus", color = YttaError, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { deletingApp = null }) { Text("Batal", color = YttaTextSecondary) }
            }
        )
    }

    if (showPicker) {
        val filtered = allApps.filter {
            searchQuery.isBlank() || it.label.contains(searchQuery, ignoreCase = true) || it.packageName.contains(searchQuery, ignoreCase = true)
        }
        AlertDialog(
            onDismissRequest = { showPicker = false },
            containerColor = Color(0xFF120A24),
            title = { Text("Pilih Game / Aplikasi", color = YttaNeonBlue, fontWeight = FontWeight.Bold) },
            text = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        label = { Text("Cari nama game...") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    LazyColumn(modifier = Modifier.height(340.dp)) {
                        items(filtered, key = { it.packageName }) { app ->
                            val isOn = app.packageName in selectedPackages
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        val next = if (isOn) selectedPackages - app.packageName else {
                                            profiles[app.packageName] = loadGameProfile(context, app.packageName)
                                            selectedPackages + app.packageName
                                        }
                                        selectedPackages = next
                                        saveSelectedGames(context, next)
                                    }
                                    .padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AppIcon(app.packageName, 32)
                                Spacer(modifier = Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(app.label, color = YttaTextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                    Text(app.packageName, color = YttaTextSecondary, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                                }
                                Switch(
                                    checked = isOn,
                                    onCheckedChange = { checked ->
                                        val next = if (checked) {
                                            profiles[app.packageName] = loadGameProfile(context, app.packageName)
                                            selectedPackages + app.packageName
                                        } else selectedPackages - app.packageName
                                        selectedPackages = next
                                        saveSelectedGames(context, next)
                                    }
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showPicker = false }) { Text("Selesai", color = YttaNeonBlue, fontWeight = FontWeight.Bold) }
            }
        )
    }

    editingApp?.let { targetApp ->
        val initial = profiles[targetApp.packageName] ?: loadGameProfile(context, targetApp.packageName)
        var mode by remember(targetApp.packageName) { mutableStateOf(initial.gameMode) }
        var fps by remember(targetApp.packageName) { mutableIntStateOf(initial.targetFps) }
        var downscale by remember(targetApp.packageName) { mutableStateOf(initial.downscale) }
        var anim by remember(targetApp.packageName) { mutableStateOf(initial.animScale) }
        var pointer by remember(targetApp.packageName) { mutableFloatStateOf(initial.pointerSpeed.toFloat()) }
        var killBg by remember(targetApp.packageName) { mutableStateOf(initial.killBgOnLaunch) }
        var clearCache by remember(targetApp.packageName) { mutableStateOf(initial.clearCacheOnLaunch) }
        var dnd by remember(targetApp.packageName) { mutableStateOf(initial.enableDnd) }
        var lockBright by remember(targetApp.packageName) { mutableStateOf(initial.lockBrightness) }
        var freezePreset by remember(targetApp.packageName) { mutableStateOf(initial.freezePresetOnLaunch) }

        AlertDialog(
            onDismissRequest = { editingApp = null },
            containerColor = Color(0xFF120A24),
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AppIcon(targetApp.packageName, 34)
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(targetApp.label, color = YttaNeonBlue, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        Text(targetApp.packageName, color = YttaTextSecondary, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                    }
                }
            },
            text = {
                Column(modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Game Mode (Android 12+)", color = YttaTextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("performance", "standard", "battery").forEach { m ->
                            FilterChip(selected = mode == m, onClick = { mode = m }, label = { Text(m.replaceFirstChar { it.uppercase() }, fontSize = 10.sp) })
                        }
                    }
                    Text("Target Refresh Rate / FPS", color = YttaTextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(0 to "Auto", 60 to "60", 90 to "90", 120 to "120").forEach { (value, label) ->
                            FilterChip(selected = fps == value, onClick = { fps = value }, label = { Text(label, fontSize = 10.sp) })
                        }
                    }
                    Text("GPU Downscale (Android 12+)", color = YttaTextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf("off" to "Off", "0.9" to "0.9", "0.85" to "0.85", "0.75" to "0.75", "0.7" to "0.7").forEach { (value, label) ->
                            FilterChip(selected = downscale == value, onClick = { downscale = value }, label = { Text(label, fontSize = 9.sp) })
                        }
                    }
                    Text("Animation Scale", color = YttaTextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("0", "0.5", "1.0").forEach { s ->
                            FilterChip(selected = anim == s, onClick = { anim = s }, label = { Text("${s}x", fontSize = 11.sp) })
                        }
                    }
                    Text("Pointer Speed: ${pointer.toInt()} (-7 s/d 7)", color = YttaTextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Slider(value = pointer, onValueChange = { pointer = it }, valueRange = -7f..7f, steps = 13)

                    ToggleRow("Legakan RAM saat mulai (am kill-all)", killBg) { killBg = it }
                    ToggleRow("Hapus cache saat mulai (pm trim-caches)", clearCache) { clearCache = it }
                    ToggleRow("Mode Jangan Ganggu (DND) otomatis", dnd) { dnd = it }
                    ToggleRow("Kunci auto-brightness saat main", lockBright) { lockBright = it }
                    ToggleRow("Freeze preset aplikasi otomatis", freezePreset) { freezePreset = it }

                    OutlinedButton(
                        enabled = active != AccessBackend.NONE,
                        onClick = {
                            appState[targetApp.packageName] = "Compile..."
                            toast(context, "Mengompilasi shader ${targetApp.label}...")
                            scope.launch(Dispatchers.IO) {
                                val r = DualAccessManager.exec("cmd package compile -m speed-profile -f ${targetApp.packageName}")
                                withContext(Dispatchers.Main) {
                                    appState[targetApp.packageName] = if (r.success) "OK" else "Gagal"
                                    toast(context, if (r.success) "Compile ${targetApp.label} selesai!" else "Gagal: ${r.stderr}")
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth().height(38.dp)
                    ) { Text("Compile Shader Game Ini", color = YttaNeonBlue, fontSize = 12.sp) }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val updated = GameBoostProfile(mode, fps, downscale, anim, pointer.toInt(), killBg, clearCache, dnd, lockBright, freezePreset)
                    profiles[targetApp.packageName] = updated
                    saveGameProfile(context, targetApp.packageName, updated)
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    toast(context, "Setting ${targetApp.label} disimpan!")
                    editingApp = null
                }) { Text("Simpan", color = YttaNeonBlue, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { editingApp = null }) { Text("Batal", color = YttaTextSecondary) }
            }
        )
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = YttaTextPrimary, fontSize = 12.sp, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
fun OptimizerScreen() {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val active = DualAccessManager.activeBackend()
    val logs by DualAccessManager.logs.collectAsState()
    var running by remember { mutableStateOf(false) }
    var showDoneCheck by remember { mutableStateOf(false) }
    var lastReport by remember { mutableStateOf("Belum dijalankan.") }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("BOOST NOW ENGINE", color = YttaNeonBlue, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
        GlassCard(fillColor = CardDarkFill) {
            StatusPill("Backend", active.label, if (active == AccessBackend.NONE) YttaWarning else YttaSuccess)
            Spacer(modifier = Modifier.height(8.dp))
            AnimatedVisibility(visible = running, enter = fadeIn(), exit = fadeOut()) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 6.dp)) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = YttaNeonBlue)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Sedang menjalankan perintah sistem...", color = YttaNeonBlue, fontSize = 12.sp)
                }
            }
            DoneCheckBanner(visible = showDoneCheck, text = lastReport)
            if (!showDoneCheck) Text(lastReport, color = YttaNeonBlue, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(4.dp))
            Text("Aksi nyata: simpan snapshot permanen, legakan RAM, animation scale 0.5x, game mode performance MLBB, dan compile shader MLBB.", color = YttaTextSecondary, fontSize = 12.sp)
            Spacer(modifier = Modifier.height(12.dp))
            NeonGradientButton(
                text = if (running) "MENJALANKAN OPTIMASI..." else "BOOST NOW",
                enabled = !running && active != AccessBackend.NONE,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    running = true
                    showDoneCheck = false
                    lastReport = "Menjalankan optimasi nyata..."
                    scope.launch(Dispatchers.IO) {
                        snapshotSettingsIfNeeded(context)
                        val r0 = DualAccessManager.exec("am kill-all")
                        val r1 = DualAccessManager.exec("settings put global window_animation_scale 0.5")
                        val r2 = DualAccessManager.exec("settings put global transition_animation_scale 0.5")
                        val r3 = DualAccessManager.exec("settings put global animator_duration_scale 0.5")
                        val r4 = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) DualAccessManager.exec("cmd game mode performance com.mobile.legends") else null
                        val r5 = DualAccessManager.exec("cmd package compile -m speed-profile -f com.mobile.legends")
                        val okCount = listOfNotNull(r0, r1, r2, r3, r4, r5).count { it.success }
                        val total = listOfNotNull(r0, r1, r2, r3, r4, r5).size
                        BoostNotificationHelper.showBoostActive(context, "Mode Boost")
                        withContext(Dispatchers.Main) {
                            running = false
                            lastReport = "Selesai: $okCount/$total perintah berhasil."
                            showDoneCheck = true
                            toast(context, lastReport)
                        }
                    }
                }
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(
                enabled = !running && active != AccessBackend.NONE,
                onClick = {
                    running = true
                    showDoneCheck = false
                    scope.launch(Dispatchers.IO) {
                        val (ok, total) = PersistentStore.restoreAllSettings(context, unfreezePreset = true)
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) DualAccessManager.exec("cmd game mode standard com.mobile.legends")
                        BoostNotificationHelper.cancel(context)
                        withContext(Dispatchers.Main) {
                            running = false
                            lastReport = "Pengaturan awal dipulihkan ($ok/$total)."
                            showDoneCheck = true
                            toast(context, lastReport)
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth().height(38.dp)
            ) { Text("Restore Pengaturan Awal", color = YttaTextPrimary) }
        }
        GlassCard(fillColor = Color(0xCC05030C)) {
            Text("Execution Log • BOOST NOW", color = YttaNeonBlue, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(6.dp))
            Text(logs.takeLast(15).joinToString("\n").ifBlank { "[INFO] Siap dijalankan." }, color = Color(0xFFD8B4FE), fontSize = 10.sp, fontFamily = FontFamily.Monospace)
        }
    }
}

@Composable
fun BackgroundScreen() {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val apps = remember { loadUserApps(context) }
    val appState = remember { mutableStateMapOf<String, String>() }
    var presetPkgs by remember { mutableStateOf(PersistentStore.getPresetFreeze(context)) }
    val active = DualAccessManager.activeBackend()
    var batchBusy by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        apps.forEach { app ->
            if (isAppSuspended(context, app.packageName)) appState[app.packageName] = "FROZEN"
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("BACKGROUND & FREEZE", color = YttaNeonBlue, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
        GlassCard(fillColor = CardDarkFill) {
            StatusPill("Backend", active.label, if (active == AccessBackend.NONE) YttaWarning else YttaSuccess)
            Spacer(modifier = Modifier.height(6.dp))
            Text("Geser saklar untuk memilih Preset Freeze (${presetPkgs.size} aktif). Status FROZEN otomatis terbaca dari sistem.", color = YttaTextSecondary, fontSize = 11.sp)
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    enabled = !batchBusy && active != AccessBackend.NONE && presetPkgs.isNotEmpty(),
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        batchBusy = true
                        scope.launch(Dispatchers.IO) {
                            var ok = 0
                            presetPkgs.forEach { pkg ->
                                val r = DualAccessManager.exec("pm suspend $pkg")
                                if (r.success && r.stdout.contains("true")) {
                                    ok++
                                    withContext(Dispatchers.Main) { appState[pkg] = "FROZEN" }
                                }
                            }
                            withContext(Dispatchers.Main) {
                                batchBusy = false
                                toast(context, "$ok/${presetPkgs.size} aplikasi preset di-FREEZE!")
                            }
                        }
                    },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    modifier = Modifier.weight(1f).height(36.dp)
                ) { Text("Freeze Preset", color = YttaElectricViolet, fontSize = 11.sp, fontWeight = FontWeight.Bold) }

                OutlinedButton(
                    enabled = !batchBusy && active != AccessBackend.NONE,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        batchBusy = true
                        val targets = apps.filter { appState[it.packageName] == "FROZEN" || it.packageName in presetPkgs }
                        scope.launch(Dispatchers.IO) {
                            var ok = 0
                            targets.forEach { app ->
                                val r = DualAccessManager.exec("pm unsuspend ${app.packageName}")
                                if (r.success && r.stdout.contains("false")) {
                                    ok++
                                    withContext(Dispatchers.Main) { appState[app.packageName] = "AKTIF" }
                                }
                            }
                            withContext(Dispatchers.Main) {
                                batchBusy = false
                                toast(context, "$ok aplikasi di-UNFREEZE!")
                            }
                        }
                    },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    modifier = Modifier.weight(1f).height(36.dp)
                ) { Text("Unfreeze Semua", color = YttaNeonBlue, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
            }
        }
        apps.forEach { app ->
            val st = appState[app.packageName]
            val inPreset = app.packageName in presetPkgs
            val pillColor by animateColorAsState(
                targetValue = when (st) {
                    "FROZEN" -> YttaElectricViolet
                    "STOPPED" -> YttaWarning
                    "AKTIF" -> YttaSuccess
                    else -> YttaError
                },
                animationSpec = tween(260), label = "bg_pill"
            )
            GlassCard(fillColor = CardDarkFill) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    AppIcon(app.packageName, 36)
                    Spacer(modifier = Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(app.label, color = YttaTextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        Text(app.packageName, color = YttaTextSecondary, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                    }
                    AnimatedVisibility(visible = st != null, enter = fadeIn(), exit = fadeOut()) {
                        StatusPill("Status", st ?: "", pillColor)
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Switch(
                        checked = inPreset,
                        onCheckedChange = { checked ->
                            val next = if (checked) presetPkgs + app.packageName else presetPkgs - app.packageName
                            presetPkgs = next
                            PersistentStore.savePresetFreeze(context, next)
                        }
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(
                        onClick = {
                            scope.launch(Dispatchers.IO) {
                                val r = DualAccessManager.exec("am force-stop ${app.packageName}")
                                withContext(Dispatchers.Main) {
                                    appState[app.packageName] = if (r.success) "STOPPED" else "GAGAL"
                                    toast(context, if (r.success) "${app.label} dihentikan!" else "Gagal: ${r.stderr}")
                                }
                            }
                        },
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                        modifier = Modifier.weight(1f).height(34.dp)
                    ) { Text("Stop", color = YttaWarning, fontSize = 11.sp) }
                    OutlinedButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            scope.launch(Dispatchers.IO) {
                                val r = DualAccessManager.exec("pm suspend ${app.packageName}")
                                val isFrozen = r.success && r.stdout.contains("true")
                                withContext(Dispatchers.Main) {
                                    appState[app.packageName] = if (isFrozen) "FROZEN" else "GAGAL"
                                    toast(context, if (isFrozen) "${app.label} di-FREEZE!" else "Gagal freeze: ${r.stderr.ifBlank { r.stdout }}")
                                }
                            }
                        },
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                        modifier = Modifier.weight(1f).height(34.dp)
                    ) { Text("Freeze", color = YttaElectricViolet, fontSize = 11.sp) }
                    OutlinedButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            scope.launch(Dispatchers.IO) {
                                val r = DualAccessManager.exec("pm unsuspend ${app.packageName}")
                                val isActive = r.success && r.stdout.contains("false")
                                withContext(Dispatchers.Main) {
                                    appState[app.packageName] = if (isActive) "AKTIF" else "GAGAL"
                                    toast(context, if (isActive) "${app.label} aktif kembali!" else "Gagal unfreeze: ${r.stderr.ifBlank { r.stdout }}")
                                }
                            }
                        },
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                        modifier = Modifier.weight(1f).height(34.dp)
                    ) { Text("Unfreeze", color = YttaNeonBlue, fontSize = 11.sp) }
                }
            }
        }
    }
}

@Composable
fun FpsScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val currentHz = remember { context.display?.refreshRate?.toInt() ?: 60 }
    var targetFps by remember { mutableIntStateOf(currentHz) }
    var status by remember { mutableStateOf("Refresh rate layar aktual: ${currentHz}Hz. FPS game tetap dibatasi engine game.") }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("FPS & REFRESH RATE", color = YttaNeonBlue, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
        GlassCard(fillColor = CardDarkFill) {
            Text(status, color = YttaTextSecondary, fontSize = 12.sp)
            Spacer(modifier = Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(60, 90, 120).forEach { hz ->
                    FilterChip(selected = targetFps == hz, onClick = { targetFps = hz }, label = { Text("${hz} Hz/FPS") })
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            NeonGradientButton(
                text = "TERAPKAN $targetFps HZ/FPS",
                onClick = {
                    scope.launch(Dispatchers.IO) {
                        snapshotSettingsIfNeeded(context)
                        val r1 = DualAccessManager.exec("settings put system min_refresh_rate $targetFps")
                        val r2 = DualAccessManager.exec("settings put system peak_refresh_rate $targetFps")
                        val r3 = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) DualAccessManager.exec("cmd game set --mode 2 --fps $targetFps com.mobile.legends") else null
                        val ok = r1.success && r2.success && (r3?.success != false)
                        withContext(Dispatchers.Main) {
                            status = if (ok) "[SUCCESS] Target $targetFps Hz/FPS diterapkan." else "[ERROR] Sebagian gagal, cek Execution Log."
                            toast(context, if (ok) "$targetFps Hz/FPS diterapkan!" else "Gagal menerapkan.")
                        }
                    }
                }
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(
                onClick = {
                    scope.launch(Dispatchers.IO) {
                        DualAccessManager.exec("settings delete system min_refresh_rate")
                        DualAccessManager.exec("settings delete system peak_refresh_rate")
                        withContext(Dispatchers.Main) {
                            status = "[SUCCESS] Refresh rate dikembalikan ke Auto."
                            toast(context, "Refresh rate Auto aktif")
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth().height(38.dp)
            ) { Text("Reset Auto Refresh Rate", color = YttaTextPrimary) }
        }
    }
}

@Composable
fun TouchScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val metrics = context.resources.displayMetrics
    var pointerSpeed by remember { mutableFloatStateOf(0f) }
    var touchPos by remember { mutableStateOf<Offset?>(null) }
    var status by remember { mutableStateOf("Geser slider lalu tekan Simpan.") }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("TOUCH MANAGER", color = YttaNeonBlue, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
        GlassCard(fillColor = CardDarkFill) {
            Text("Resolusi: ${metrics.widthPixels} x ${metrics.heightPixels} • DPI: ${metrics.densityDpi}", color = YttaTextPrimary, fontSize = 13.sp)
            Text("Hardware Touch Sampling Rate: NOT SUPPORTED tanpa akses root/driver.", color = YttaWarning, fontSize = 11.sp)
            Spacer(modifier = Modifier.height(10.dp))
            Text("Pointer Speed: ${pointerSpeed.toInt()} (-7 s/d 7) • $status", color = YttaTextSecondary, fontSize = 12.sp)
            Slider(value = pointerSpeed, onValueChange = { pointerSpeed = it }, valueRange = -7f..7f, steps = 13)
            NeonGradientButton(
                text = "SIMPAN POINTER SPEED",
                onClick = {
                    scope.launch(Dispatchers.IO) {
                        snapshotSettingsIfNeeded(context)
                        val r = DualAccessManager.exec("settings put system pointer_speed ${pointerSpeed.toInt()}")
                        withContext(Dispatchers.Main) {
                            status = if (r.success) "Tersimpan (${pointerSpeed.toInt()})" else "Gagal!"
                            toast(context, if (r.success) "Pointer speed diset ke ${pointerSpeed.toInt()}" else "Gagal: ${r.stderr}")
                        }
                    }
                }
            )
        }
        GlassCard(fillColor = CardDarkFill) {
            Text("Touch Test Canvas (Geser jari di area bawah)", color = YttaNeonBlue, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(8.dp))
            Canvas(
                modifier = Modifier.fillMaxWidth().height(180.dp).clip(RoundedCornerShape(14.dp)).background(Color(0xFF0A061A))
                    .pointerInput(Unit) { detectDragGestures { change, _ -> touchPos = change.position } }
            ) {
                touchPos?.let { p ->
                    drawCircle(color = Color(0xFF00D4FF), radius = 32f, center = p)
                    drawCircle(color = Color(0xFF9D4EDD), radius = 14f, center = p)
                }
            }
        }
    }
}

@Composable
fun ToolsScreen() {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val active = DualAccessManager.activeBackend()
    val currentHz = remember { context.display?.refreshRate?.toInt() ?: 60 }
    val metrics = context.resources.displayMetrics
    val socName = remember { if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) Build.SOC_MODEL else Build.HARDWARE }
    val cpuCores = remember { Runtime.getRuntime().availableProcessors() }
    val abi = remember { Build.SUPPORTED_ABIS.firstOrNull() ?: "unknown" }

    var level by remember { mutableIntStateOf(-1) }
    var tempC by remember { mutableFloatStateOf(0f) }
    val initialRam = remember { readAvailRamBytes(context) }
    var availRamBytes by remember { mutableStateOf(initialRam.first) }
    val totalRamBytes = initialRam.second
    var freeStorageBytes by remember { mutableStateOf(readFreeStorageBytes()) }
    var cpuFreqText by remember { mutableStateOf("Memeriksa...") }

    LaunchedEffect(active) {
        while (true) {
            val bat = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            level = bat?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
            tempC = (bat?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0) / 10f
            availRamBytes = readAvailRamBytes(context).first
            freeStorageBytes = readFreeStorageBytes()
            if (active == AccessBackend.NONE) {
                cpuFreqText = "Butuh iAdb/Shizuku"
            } else {
                val r = withContext(Dispatchers.IO) {
                    DualAccessManager.exec("cat /sys/devices/system/cpu/cpu0/cpufreq/scaling_cur_freq")
                }
                val khz = r.stdout.trim().toLongOrNull()
                cpuFreqText = if (r.success && khz != null && khz > 0L) String.format("%.2f GHz", khz / 1_000_000f) else "Terkunci (non-root)"
            }
            delay(3000)
        }
    }

    val usedRamFraction = remember(availRamBytes, totalRamBytes) {
        if (totalRamBytes > 0L) ((totalRamBytes - availRamBytes).toFloat() / totalRamBytes.toFloat()).coerceIn(0f, 1f) else 0f
    }

    var animStatus by remember { mutableStateOf("Pilih skala animasi:") }
    var resStatus by remember { mutableStateOf("Resolusi saat ini: ${metrics.widthPixels} x ${metrics.heightPixels}") }
    var cleaningCache by remember { mutableStateOf(false) }
    var cacheDone by remember { mutableStateOf(false) }
    var cacheStatus by remember { mutableStateOf("Menghapus cache semua aplikasi via sistem (pm trim-caches).") }
    var cleaningRam by remember { mutableStateOf(false) }
    var ramDone by remember { mutableStateOf(false) }
    var ramStatus by remember { mutableStateOf("Menutup proses background yang nganggur (am kill-all).") }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("TOOLS & MONITOR", color = YttaNeonBlue, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)

        GlassCard(fillColor = CardDarkFill) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("MINI HUD • ${Build.MODEL}", color = YttaNeonBlue, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                StatusPill("Akses", active.label, if (active == AccessBackend.NONE) YttaWarning else YttaSuccess)
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                StatusPill("Layar", "${currentHz}Hz", YttaNeonBlue)
                StatusPill("Baterai", "$level%", if (level > 20) YttaSuccess else YttaWarning)
                StatusPill("Suhu", "${tempC}°C", if (tempC < 40f) YttaSuccess else YttaWarning)
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text("CPU: $socName • $cpuCores Core ($abi) • Core0: $cpuFreqText", color = YttaTextPrimary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            Text("CPU Load %: tidak tersedia tanpa root (dibatasi SELinux Android).", color = YttaTextSecondary, fontSize = 10.sp)
            Spacer(modifier = Modifier.height(10.dp))
            Text("RAM Terpakai: ${(usedRamFraction * 100).toInt()}% • Bebas ${String.format("%.2f / %.2f GB", availRamBytes / 1e9, totalRamBytes / 1e9)}", color = YttaNeonBlue, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(4.dp))
            LinearProgressIndicator(
                progress = { usedRamFraction },
                color = if (usedRamFraction > 0.85f) YttaWarning else YttaNeonBlue,
                trackColor = Color(0xFF1F1638),
                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(4.dp))
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text("Storage Kosong: ${String.format("%.2f GB", freeStorageBytes / (1024f * 1024f * 1024f))} • Android ${Build.VERSION.RELEASE}", color = YttaTextSecondary, fontSize = 11.sp)
        }

        GlassCard(fillColor = CardDarkFill) {
            Text("Resolusi Layar (GPU Saver • wm size)", color = YttaTextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Text(resStatus, color = YttaTextSecondary, fontSize = 11.sp)
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                val presets = listOf("90%" to 0.9f, "80%" to 0.8f, "70%" to 0.7f)
                presets.forEach { (label, factor) ->
                    OutlinedButton(
                        enabled = active != AccessBackend.NONE,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            scope.launch(Dispatchers.IO) {
                                val sizeOut = DualAccessManager.exec("wm size")
                                val phys = Regex("(\\d+)x(\\d+)").find(sizeOut.stdout)
                                val baseW = phys?.groupValues?.get(1)?.toIntOrNull() ?: metrics.widthPixels
                                val baseH = phys?.groupValues?.get(2)?.toIntOrNull() ?: metrics.heightPixels
                                val newW = ((baseW * factor).toInt() / 2) * 2
                                val newH = ((baseH * factor).toInt() / 2) * 2
                                val r = DualAccessManager.exec("wm size ${newW}x${newH}")
                                withContext(Dispatchers.Main) {
                                    resStatus = if (r.success) "Aktif: ${newW}x${newH} ($label)" else "Gagal: ${r.stderr}"
                                    toast(context, if (r.success) "Resolusi diubah ke ${newW}x${newH}" else "Gagal ubah resolusi")
                                }
                            }
                        },
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                        modifier = Modifier.weight(1f).height(34.dp)
                    ) { Text(label, color = YttaNeonBlue, fontSize = 11.sp) }
                }
                OutlinedButton(
                    enabled = active != AccessBackend.NONE,
                    onClick = {
                        scope.launch(Dispatchers.IO) {
                            val r = DualAccessManager.exec("wm size reset")
                            withContext(Dispatchers.Main) {
                                resStatus = if (r.success) "Resolusi dikembalikan ke Normal." else "Gagal reset."
                                toast(context, if (r.success) "Resolusi Normal aktif!" else "Gagal reset resolusi")
                            }
                        }
                    },
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                    modifier = Modifier.weight(1.1f).height(34.dp)
                ) { Text("Reset", color = YttaSuccess, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
            }
        }

        GlassCard(fillColor = CardDarkFill) {
            Text("Hapus Cache Semua Aplikasi", color = YttaTextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            DoneCheckBanner(visible = cacheDone, text = cacheStatus)
            if (!cacheDone) Text(cacheStatus, color = YttaTextSecondary, fontSize = 11.sp)
            Spacer(modifier = Modifier.height(8.dp))
            NeonGradientButton(
                text = if (cleaningCache) "MEMBERSIHKAN CACHE..." else "HAPUS SEMUA CACHE",
                enabled = !cleaningCache && active != AccessBackend.NONE,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    cleaningCache = true
                    cacheDone = false
                    cacheStatus = "Menjalankan pm trim-caches..."
                    scope.launch(Dispatchers.IO) {
                        val before = readFreeStorageBytes()
                        val r = DualAccessManager.exec("pm trim-caches 999999999999")
                        delay(1500)
                        val after = readFreeStorageBytes()
                        val freedMb = ((after - before) / (1024f * 1024f)).coerceAtLeast(0f)
                        withContext(Dispatchers.Main) {
                            freeStorageBytes = after
                            cleaningCache = false
                            cacheStatus = if (r.success) "Selesai! Storage +${String.format("%.1f MB", freedMb)}." else "Gagal: ${r.stderr.ifBlank { r.stdout }}"
                            cacheDone = r.success
                            toast(context, if (r.success) "Cache dibersihkan (+${String.format("%.0f MB", freedMb)})" else "Gagal hapus cache")
                        }
                    }
                }
            )
            Spacer(modifier = Modifier.height(14.dp))
            Text("Legakan RAM (Kill Background)", color = YttaTextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            DoneCheckBanner(visible = ramDone, text = ramStatus)
            if (!ramDone) Text(ramStatus, color = YttaTextSecondary, fontSize = 11.sp)
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(
                enabled = !cleaningRam && active != AccessBackend.NONE,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    cleaningRam = true
                    ramDone = false
                    ramStatus = "Menjalankan am kill-all..."
                    scope.launch(Dispatchers.IO) {
                        val before = readAvailRamBytes(context).first
                        val r = DualAccessManager.exec("am kill-all")
                        delay(1200)
                        val after = readAvailRamBytes(context).first
                        val diffMb = (after - before) / (1024f * 1024f)
                        withContext(Dispatchers.Main) {
                            availRamBytes = after
                            cleaningRam = false
                            val sign = if (diffMb >= 0f) "+" else ""
                            ramStatus = if (r.success) "RAM: ${String.format("%.2f GB", before / 1e9)} → ${String.format("%.2f GB", after / 1e9)} ($sign${String.format("%.0f MB", diffMb)})" else "Gagal: ${r.stderr.ifBlank { r.stdout }}"
                            ramDone = r.success
                            toast(context, if (r.success) "RAM diperbarui (${String.format("%.2f GB", after / 1e9)} bebas)" else "Gagal legakan RAM")
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth().height(38.dp)
            ) { Text(if (cleaningRam) "MELEGAKAN RAM..." else "LEGAKAN RAM SEKARANG", color = YttaNeonBlue, fontWeight = FontWeight.Bold) }
        }

        GlassCard(fillColor = CardDarkFill) {
            Text("Animation Scale • $animStatus", color = YttaTextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("0", "0.5", "1.0").forEach { s ->
                    OutlinedButton(
                        onClick = {
                            scope.launch(Dispatchers.IO) {
                                snapshotSettingsIfNeeded(context)
                                val r1 = DualAccessManager.exec("settings put global window_animation_scale $s")
                                val r2 = DualAccessManager.exec("settings put global transition_animation_scale $s")
                                val r3 = DualAccessManager.exec("settings put global animator_duration_scale $s")
                                val ok = r1.success && r2.success && r3.success
                                withContext(Dispatchers.Main) {
                                    animStatus = if (ok) "Aktif ${s}x" else "Gagal"
                                    toast(context, if (ok) "Animasi diset ke ${s}x" else "Gagal mengubah animasi")
                                }
                            }
                        },
                        modifier = Modifier.weight(1f).height(36.dp)
                    ) { Text("${s}x", color = YttaNeonBlue) }
                }
            }
        }
    }
}

@Composable
fun ExecutionLogScreen() {
    val context = LocalContext.current
    val logs by DualAccessManager.logs.collectAsState()
    var filter by remember { mutableStateOf("ALL") }

    val filteredLogs = remember(logs, filter) {
        when (filter) {
            "SUCCESS" -> logs.filter { it.contains("SUCCESS", ignoreCase = true) }
            "ERROR" -> logs.filter { it.contains("ERROR", ignoreCase = true) || it.contains("FAIL", ignoreCase = true) }
            "IADB" -> logs.filter { it.contains("iAdb", ignoreCase = true) }
            else -> logs
        }
    }
    val fullText = if (filteredLogs.isEmpty()) "[INFO] Tidak ada log untuk filter ini." else filteredLogs.joinToString("\n")

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("LIVE EXECUTION LOG", color = YttaNeonBlue, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("ALL" to "Semua", "SUCCESS" to "Success", "ERROR" to "Error", "IADB" to "iAdb").forEach { (key, label) ->
                FilterChip(selected = filter == key, onClick = { filter = key }, label = { Text(label, fontSize = 11.sp) })
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = {
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("YTTA Log", fullText))
                    toast(context, "Log disalin!")
                },
                modifier = Modifier.weight(1f).height(36.dp)
            ) { Text("Copy", color = YttaNeonBlue, fontSize = 12.sp) }
            OutlinedButton(
                onClick = {
                    val saved = saveLogToDownloads(context, fullText)
                    toast(context, if (saved != null) "Tersimpan: Download/$saved" else "Gagal simpan file log")
                },
                modifier = Modifier.weight(1f).height(36.dp)
            ) { Text("Simpan .txt", color = YttaSuccess, fontSize = 12.sp) }
            OutlinedButton(
                onClick = { DualAccessManager.clearLogs() },
                modifier = Modifier.weight(1f).height(36.dp)
            ) { Text("Clear", color = YttaTextPrimary, fontSize = 12.sp) }
        }
        GlassCard(fillColor = Color(0xCC05030C)) {
            Text(fullText, color = Color(0xFFD8B4FE), fontSize = 10.sp, fontFamily = FontFamily.Monospace)
        }
    }
}

@Composable
fun SettingsScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snaps = remember { PersistentStore.getSnapshots(context) }
    var keepAlive by remember {
        mutableStateOf(
            YttaKeepAliveService.isServiceActive || PersistentStore.isKeepAliveEnabled(context)
        )
    }
    var batteryUnrestricted by remember {
        mutableStateOf(YttaKeepAliveService.isBatteryIgnored(context))
    }

    LaunchedEffect(Unit) {
        while (true) {
            batteryUnrestricted = YttaKeepAliveService.isBatteryIgnored(context)
            delay(2500)
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("SETTINGS & RESTORE", color = YttaNeonBlue, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)

        GlassCard(fillColor = CardDarkFill) {
            Text("Mode Latar Belakang (Keep-Alive)", color = YttaNeonBlue, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(6.dp))
            ToggleRow(
                label = "Tetap berjalan di latar belakang saat main game",
                checked = keepAlive
            ) { enabled ->
                keepAlive = enabled
                if (enabled) {
                    YttaKeepAliveService.start(context)
                    toast(context, "Mode Keep-Alive aktif!")
                } else {
                    YttaKeepAliveService.stop(context)
                    toast(context, "Mode Keep-Alive dimatikan.")
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            StatusPill(
                label = "Optimasi Baterai",
                value = if (batteryUnrestricted) "Tidak Dibatasi" else "Dibatasi Sistem",
                dotColor = if (batteryUnrestricted) YttaSuccess else YttaWarning
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(
                onClick = { YttaKeepAliveService.requestIgnoreBattery(context) },
                modifier = Modifier.fillMaxWidth().height(36.dp)
            ) {
                Text(
                    if (batteryUnrestricted) "Buka Pengaturan Baterai" else "Izinkan Tanpa Batas Baterai",
                    color = YttaNeonBlue,
                    fontSize = 12.sp
                )
            }
        }

        GlassCard(fillColor = CardDarkFill) {
            Text("YTTA BOOSTER v${BuildConfig.VERSION_NAME}", color = YttaTextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Text("Package: ${BuildConfig.APPLICATION_ID}", color = YttaTextSecondary, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
            Text("Snapshot permanen tersimpan: ${snaps.size} item", color = YttaTextSecondary, fontSize = 12.sp)
            Spacer(modifier = Modifier.height(10.dp))
            NeonGradientButton(
                text = "RESTORE SEMUA PENGATURAN AWAL",
                onClick = {
                    scope.launch(Dispatchers.IO) {
                        val (ok, total) = PersistentStore.restoreAllSettings(context, unfreezePreset = true)
                        BoostNotificationHelper.cancel(context)
                        withContext(Dispatchers.Main) { toast(context, "$ok/$total pengaturan & preset dipulihkan!") }
                    }
                }
            )
        }
    }
}
