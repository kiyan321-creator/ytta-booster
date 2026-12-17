package com.yttaa.booster.ui.screens

import android.app.ActivityManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yttaa.booster.BuildConfig
import com.yttaa.booster.core.access.AccessBackend
import com.yttaa.booster.core.access.DualAccessManager
import com.yttaa.booster.ui.theme.GlassCard
import com.yttaa.booster.ui.theme.NeonGradientButton
import com.yttaa.booster.ui.theme.StatusPill
import com.yttaa.booster.ui.theme.YttaElectricViolet
import com.yttaa.booster.ui.theme.YttaNeonBlue
import com.yttaa.booster.ui.theme.YttaSuccess
import com.yttaa.booster.ui.theme.YttaTextPrimary
import com.yttaa.booster.ui.theme.YttaTextSecondary
import com.yttaa.booster.ui.theme.YttaWarning
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class SimpleAppInfo(val label: String, val packageName: String)

private fun loadUserApps(context: Context): List<SimpleAppInfo> {
    val pm = context.packageManager
    return pm.getInstalledApplications(0)
        .filter { (it.flags and ApplicationInfo.FLAG_SYSTEM) == 0 && it.packageName != context.packageName }
        .map { SimpleAppInfo(pm.getApplicationLabel(it).toString(), it.packageName) }
        .sortedBy { it.label.lowercase() }
}

private fun snapshotSettingsIfNeeded() {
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
            DualAccessManager.saveSnapshot(k, r.stdout)
        }
    }
}

@Composable
fun GamesScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val apps = remember { loadUserApps(context) }
    var status by remember { mutableStateOf("Pilih game untuk Launch atau Compile Shader.") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("GAME MANAGER", color = YttaNeonBlue, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
        GlassCard {
            Text(status, color = YttaTextSecondary, fontSize = 12.sp)
        }
        apps.forEach { app ->
            GlassCard {
                Text(app.label, color = YttaTextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Text(app.packageName, color = YttaTextSecondary, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            context.packageManager.getLaunchIntentForPackage(app.packageName)?.let {
                                context.startActivity(it)
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) { Text("Launch", color = YttaNeonBlue, fontSize = 12.sp) }
                    OutlinedButton(
                        onClick = {
                            status = "Mengompilasi shader ${app.label}..."
                            scope.launch(Dispatchers.IO) {
                                val r = DualAccessManager.exec("cmd package compile -m speed-profile -f ${app.packageName}")
                                withContext(Dispatchers.Main) {
                                    status = if (r.success) "[SUCCESS] Shader ${app.label} selesai." else "[ERROR] ${r.stderr}"
                                }
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) { Text("Compile", color = YttaTextPrimary, fontSize = 12.sp) }
                }
            }
        }
    }
}

@Composable
fun OptimizerScreen() {
    val scope = rememberCoroutineScope()
    val active = DualAccessManager.activeBackend()
    val logs by DualAccessManager.logs.collectAsState()
    var running by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("BOOST NOW ENGINE", color = YttaNeonBlue, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
        GlassCard {
            StatusPill(
                label = "Backend",
                value = active.label,
                dotColor = if (active == AccessBackend.NONE) YttaWarning else YttaSuccess
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                "Aksi nyata: simpan snapshot awal, set animation scale ke 0.5x, set game mode performa MLBB (jika Android 12+), dan compile shader MLBB.",
                color = YttaTextSecondary,
                fontSize = 12.sp
            )
            Spacer(modifier = Modifier.height(12.dp))
            NeonGradientButton(
                text = if (running) "MENJALANKAN OPTIMASI..." else "BOOST NOW",
                enabled = !running && active != AccessBackend.NONE,
                onClick = {
                    running = true
                    scope.launch(Dispatchers.IO) {
                        snapshotSettingsIfNeeded()
                        DualAccessManager.exec("settings put global window_animation_scale 0.5")
                        DualAccessManager.exec("settings put global transition_animation_scale 0.5")
                        DualAccessManager.exec("settings put global animator_duration_scale 0.5")
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            DualAccessManager.exec("cmd game mode performance com.mobile.legends")
                        }
                        DualAccessManager.exec("cmd package compile -m speed-profile -f com.mobile.legends")
                        withContext(Dispatchers.Main) { running = false }
                    }
                }
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(
                enabled = !running && active != AccessBackend.NONE,
                onClick = {
                    running = true
                    scope.launch(Dispatchers.IO) {
                        val snaps = DualAccessManager.getSnapshots()
                        val w = snaps["window_animation_scale"] ?: "1.0"
                        val t = snaps["transition_animation_scale"] ?: "1.0"
                        val a = snaps["animator_duration_scale"] ?: "1.0"
                        DualAccessManager.exec("settings put global window_animation_scale $w")
                        DualAccessManager.exec("settings put global transition_animation_scale $t")
                        DualAccessManager.exec("settings put global animator_duration_scale $a")
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            DualAccessManager.exec("cmd game mode standard com.mobile.legends")
                        }
                        withContext(Dispatchers.Main) { running = false }
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text("Restore Pengaturan Awal", color = YttaTextPrimary) }
        }
        GlassCard(fillColor = Color(0xCC05030C)) {
            Text("Execution Log • BOOST NOW", color = YttaNeonBlue, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                logs.takeLast(15).joinToString("\n").ifBlank { "[INFO] Siap dijalankan." },
                color = Color(0xFFD8B4FE),
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace
            )
        }
    }
}

@Composable
fun BackgroundScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val apps = remember { loadUserApps(context) }
    var status by remember { mutableStateOf("Force-stop berbeda dengan Suspend/Freeze.") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("BACKGROUND & FREEZE", color = YttaNeonBlue, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
        GlassCard { Text(status, color = YttaTextSecondary, fontSize = 12.sp) }
        apps.forEach { app ->
            GlassCard {
                Text(app.label, color = YttaTextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Text(app.packageName, color = YttaTextSecondary, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(
                        onClick = {
                            scope.launch(Dispatchers.IO) {
                                val r = DualAccessManager.exec("am force-stop ${app.packageName}")
                                withContext(Dispatchers.Main) {
                                    status = if (r.success) "[SUCCESS] Force-stop ${app.label}" else "[ERROR] ${r.stderr}"
                                }
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) { Text("Stop", color = YttaWarning, fontSize = 11.sp) }
                    OutlinedButton(
                        onClick = {
                            scope.launch(Dispatchers.IO) {
                                val r = DualAccessManager.exec("pm suspend ${app.packageName}")
                                withContext(Dispatchers.Main) {
                                    status = if (r.success) "[SUCCESS] Suspend ${app.label}" else "[BLOCKED] ${r.stderr}"
                                }
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) { Text("Freeze", color = YttaElectricViolet, fontSize = 11.sp) }
                    OutlinedButton(
                        onClick = {
                            scope.launch(Dispatchers.IO) {
                                val r = DualAccessManager.exec("pm unsuspend ${app.packageName}")
                                withContext(Dispatchers.Main) {
                                    status = if (r.success) "[SUCCESS] Unsuspend ${app.label}" else "[ERROR] ${r.stderr}"
                                }
                            }
                        },
                        modifier = Modifier.weight(1f)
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
    var targetFps by remember { mutableIntStateOf(60) }
    var status by remember { mutableStateOf("Refresh rate layar aktual: ${currentHz}Hz. Catatan: FPS game tetap dibatasi engine game.") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("FPS & REFRESH RATE", color = YttaNeonBlue, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
        GlassCard {
            Text(status, color = YttaTextSecondary, fontSize = 12.sp)
            Spacer(modifier = Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(60, 90, 120).forEach { hz ->
                    FilterChip(
                        selected = targetFps == hz,
                        onClick = { targetFps = hz },
                        label = { Text("${hz} Hz/FPS") }
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            NeonGradientButton(
                text = "TERAPKAN $targetFps HZ/FPS",
                onClick = {
                    scope.launch(Dispatchers.IO) {
                        snapshotSettingsIfNeeded()
                        DualAccessManager.exec("settings put system min_refresh_rate $targetFps")
                        DualAccessManager.exec("settings put system peak_refresh_rate $targetFps")
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            DualAccessManager.exec("cmd game set --mode 2 --fps $targetFps com.mobile.legends")
                        }
                        withContext(Dispatchers.Main) {
                            status = "[INFO] Perintah $targetFps Hz/FPS dikirim. Cek Execution Log untuk hasil."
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
                        withContext(Dispatchers.Main) { status = "[SUCCESS] Refresh rate dikembalikan ke Auto." }
                    }
                },
                modifier = Modifier.fillMaxWidth()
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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("TOUCH MANAGER", color = YttaNeonBlue, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
        GlassCard {
            Text("Resolusi: ${metrics.widthPixels} x ${metrics.heightPixels} • DPI: ${metrics.densityDpi}", color = YttaTextPrimary, fontSize = 13.sp)
            Text("Hardware Touch Sampling Rate: NOT SUPPORTED tanpa akses root/driver.", color = YttaWarning, fontSize = 11.sp)
            Spacer(modifier = Modifier.height(10.dp))
            Text("Pointer Speed: ${pointerSpeed.toInt()} (-7 s/d 7)", color = YttaTextSecondary, fontSize = 12.sp)
            Slider(value = pointerSpeed, onValueChange = { pointerSpeed = it }, valueRange = -7f..7f, steps = 13)
            NeonGradientButton(
                text = "SIMPAN POINTER SPEED",
                onClick = {
                    scope.launch(Dispatchers.IO) {
                        snapshotSettingsIfNeeded()
                        DualAccessManager.exec("settings put system pointer_speed ${pointerSpeed.toInt()}")
                    }
                }
            )
        }
        GlassCard {
            Text("Touch Test Canvas (Geser jari di area bawah)", color = YttaNeonBlue, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(8.dp))
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(180.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFF0A061A))
                    .pointerInput(Unit) {
                        detectDragGestures { change, _ ->
                            touchPos = change.position
                        }
                    }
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
    val scope = rememberCoroutineScope()
    val batteryIntent = remember {
        context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    }
    val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
    val tempC = (batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0) / 10f
    val stat = remember { StatFs(Environment.getDataDirectory().path) }
    val freeGb = stat.availableBytes / (1024f * 1024f * 1024f)
    val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
    val mem = ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("TOOLS & MONITOR", color = YttaNeonBlue, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
        GlassCard {
            Text("Perangkat: ${Build.MANUFACTURER} ${Build.MODEL}", color = YttaTextPrimary, fontSize = 13.sp)
            Text("Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}) • CPU Cores: ${Runtime.getRuntime().availableProcessors()}", color = YttaTextSecondary, fontSize = 12.sp)
            Text("RAM Bebas: ${String.format("%.2f / %.2f GB", mem.availMem / 1e9, mem.totalMem / 1e9)}", color = YttaNeonBlue, fontSize = 12.sp)
            Text("Baterai: $level% • Suhu: ${tempC}°C", color = YttaTextPrimary, fontSize = 12.sp)
            Text("Storage Kosong: ${String.format("%.1f GB", freeGb)}", color = YttaTextSecondary, fontSize = 12.sp)
        }
        GlassCard {
            Text("Animation Scale", color = YttaTextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("0", "0.5", "1.0").forEach { s ->
                    OutlinedButton(
                        onClick = {
                            scope.launch(Dispatchers.IO) {
                                snapshotSettingsIfNeeded()
                                DualAccessManager.exec("settings put global window_animation_scale $s")
                                DualAccessManager.exec("settings put global transition_animation_scale $s")
                                DualAccessManager.exec("settings put global animator_duration_scale $s")
                            }
                        },
                        modifier = Modifier.weight(1f)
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
    val fullText = if (logs.isEmpty()) "[INFO] Belum ada log eksekusi." else logs.joinToString("\n")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("LIVE EXECUTION LOG", color = YttaNeonBlue, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(
                onClick = {
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("YTTA Log", fullText))
                    Toast.makeText(context, "Log disalin!", Toast.LENGTH_SHORT).show()
                },
                modifier = Modifier.weight(1f)
            ) { Text("Copy Log", color = YttaNeonBlue) }
            OutlinedButton(
                onClick = { DualAccessManager.clearLogs() },
                modifier = Modifier.weight(1f)
            ) { Text("Clear Log", color = YttaTextPrimary) }
        }
        GlassCard(fillColor = Color(0xCC05030C)) {
            Text(fullText, color = Color(0xFFD8B4FE), fontSize = 10.sp, fontFamily = FontFamily.Monospace)
        }
    }
}

@Composable
fun SettingsScreen() {
    val scope = rememberCoroutineScope()
    val snaps = DualAccessManager.getSnapshots()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("SETTINGS & RESTORE", color = YttaNeonBlue, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
        GlassCard {
            Text("YTTA BOOSTER v${BuildConfig.VERSION_NAME}", color = YttaTextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Text("Package: ${BuildConfig.APPLICATION_ID}", color = YttaTextSecondary, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
            Text("Snapshot tersimpan: ${snaps.size} item", color = YttaTextSecondary, fontSize = 12.sp)
            Spacer(modifier = Modifier.height(10.dp))
            NeonGradientButton(
                text = "RESTORE SEMUA PENGATURAN AWAL",
                onClick = {
                    scope.launch(Dispatchers.IO) {
                        val s = DualAccessManager.getSnapshots()
                        s.forEach { (k, v) ->
                            val table = if (k.contains("refresh") || k == "pointer_speed") "system" else "global"
                            DualAccessManager.exec("settings put $table $k $v")
                        }
                    }
                }
            )
        }
    }
}
