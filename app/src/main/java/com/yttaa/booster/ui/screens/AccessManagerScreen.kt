package com.yttaa.booster.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yttaa.booster.core.access.AccessBackend
import com.yttaa.booster.core.access.AccessMode
import com.yttaa.booster.core.access.DualAccessManager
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
import kotlinx.coroutines.launch

@Composable
fun AccessManagerScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        DualAccessManager.init(context)
        DualAccessManager.refreshAll()
    }

    val accessMode by DualAccessManager.accessMode.collectAsState()
    val iadbStatus by DualAccessManager.iadbStatus.collectAsState()
    val shizukuStatus by DualAccessManager.shizukuStatus.collectAsState()
    val logs by DualAccessManager.logs.collectAsState()
    val active = DualAccessManager.activeBackend()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "DUAL ACCESS MANAGER",
            color = YttaNeonBlue,
            fontSize = 18.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 1.sp
        )

        // Status aktif
        GlassCard {
            StatusPill(
                label = "Metode Aktif",
                value = active.label,
                dotColor = if (active == AccessBackend.NONE) YttaWarning else YttaSuccess
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "Mode Akses",
                color = YttaTextPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AccessMode.entries.forEach { mode ->
                    FilterChip(
                        selected = accessMode == mode,
                        onClick = { DualAccessManager.setAccessMode(mode) },
                        label = {
                            Text(
                                text = when (mode) {
                                    AccessMode.AUTO -> "AUTO"
                                    AccessMode.IADB_ONLY -> "iAdb"
                                    AccessMode.SHIZUKU_ONLY -> "Shizuku"
                                },
                                fontSize = 12.sp
                            )
                        }
                    )
                }
            }
            Text(
                text = "AUTO MODE di Android 13+ memprioritaskan iAdb terlebih dulu, lalu fallback ke Shizuku.",
                color = YttaTextSecondary,
                fontSize = 11.sp
            )
        }

        // Kartu iAdb
        GlassCard {
            Text(
                text = "iAdb (Direkomendasikan Android 13+)",
                color = YttaNeonBlue,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(6.dp))
            StatusPill(
                label = "iAdb",
                value = when {
                    iadbStatus.isReady -> "Terhubung"
                    iadbStatus.running -> "Belum Izin / Bind"
                    iadbStatus.installed -> "Belum Aktif"
                    else -> "Belum Terpasang"
                },
                dotColor = when {
                    iadbStatus.isReady -> YttaSuccess
                    iadbStatus.running -> YttaWarning
                    else -> YttaError
                }
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(iadbStatus.lastMessage, color = YttaTextSecondary, fontSize = 12.sp)
            Spacer(modifier = Modifier.height(10.dp))
            NeonGradientButton(
                text = if (iadbStatus.isReady) "IADB SUDAH TERHUBUNG" else "HUBUNGKAN IADB",
                enabled = !iadbStatus.isReady,
                onClick = { DualAccessManager.connectIadb() }
            )
        }

        // Kartu Shizuku
        GlassCard {
            Text(
                text = "Shizuku API",
                color = YttaElectricViolet,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(6.dp))
            StatusPill(
                label = "Shizuku",
                value = when {
                    shizukuStatus.isReady -> "Terhubung"
                    shizukuStatus.running -> "Belum Izin / Bind"
                    shizukuStatus.installed -> "Belum Aktif"
                    else -> "Belum Terpasang"
                },
                dotColor = when {
                    shizukuStatus.isReady -> YttaSuccess
                    shizukuStatus.running -> YttaWarning
                    else -> YttaError
                }
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(shizukuStatus.lastMessage, color = YttaTextSecondary, fontSize = 12.sp)
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedButton(
                onClick = { DualAccessManager.connectShizuku() },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = if (shizukuStatus.isReady) "Shizuku Sudah Terhubung" else "Hubungkan Shizuku",
                    color = YttaTextPrimary
                )
            }
        }

        // Tombol Tes & Refresh
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = { DualAccessManager.refreshAll() },
                modifier = Modifier.weight(1f)
            ) {
                Text("Refresh Status", color = YttaNeonBlue, fontSize = 12.sp)
            }
            OutlinedButton(
                onClick = {
                    scope.launch(Dispatchers.IO) {
                        DualAccessManager.exec("id")
                    }
                },
                modifier = Modifier.weight(1f)
            ) {
                Text("Tes Shell (id)", color = YttaTextPrimary, fontSize = 12.sp)
            }
        }

        // Live Access Log Console
        GlassCard(fillColor = Color(0xCC05030C)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Access Manager Log",
                    color = YttaNeonBlue,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
                OutlinedButton(onClick = { DualAccessManager.clearLogs() }) {
                    Text("Clear", color = YttaTextSecondary, fontSize = 10.sp)
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = if (logs.isEmpty()) "[INFO] Belum ada log." else logs.joinToString("\n"),
                color = Color(0xFFD8B4FE),
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace
            )
        }
    }
}
