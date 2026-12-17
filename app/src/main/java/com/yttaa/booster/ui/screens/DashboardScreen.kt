package com.yttaa.booster.ui.screens

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yttaa.booster.R
import com.yttaa.booster.core.access.AccessBackend
import com.yttaa.booster.core.access.DualAccessManager
import com.yttaa.booster.ui.navigation.NavRoute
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

@Composable
fun DashboardScreen(onNavigate: (NavRoute) -> Unit) {
    val context = LocalContext.current

    LaunchedEffect(Unit) {
        DualAccessManager.init(context)
        DualAccessManager.refreshAll()
    }

    val iadbStatus by DualAccessManager.iadbStatus.collectAsState()
    val shizukuStatus by DualAccessManager.shizukuStatus.collectAsState()
    val logs by DualAccessManager.logs.collectAsState()
    val active = DualAccessManager.activeBackend()

    val memInfo = remember {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }
    }
    val totalRamGb = memInfo.totalMem / (1024f * 1024f * 1024f)
    val availRamGb = memInfo.availMem / (1024f * 1024f * 1024f)
    val refreshRate = remember { context.display?.refreshRate?.toInt() ?: 0 }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        GlassCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(
                    painter = painterResource(id = R.drawable.ytta_bg),
                    contentDescription = "Logo YTTA BOOSTER",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .border(2.dp, YttaNeonBlue, CircleShape)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = "YTTA BOOSTER",
                        color = Color.White,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.sp
                    )
                    Text(
                        text = "${Build.MANUFACTURER} ${Build.MODEL} • Android ${Build.VERSION.RELEASE}",
                        color = YttaTextSecondary,
                        fontSize = 12.sp
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatusPill(
                    label = "Shizuku",
                    value = if (shizukuStatus.isReady) "Aktif" else if (shizukuStatus.running) "Siap" else "Off",
                    dotColor = if (shizukuStatus.isReady) YttaSuccess else if (shizukuStatus.running) YttaWarning else YttaError,
                    modifier = Modifier.clickable { onNavigate(NavRoute.AccessManager) }
                )
                StatusPill(
                    label = "iAdb",
                    value = if (iadbStatus.isReady) "Aktif" else if (iadbStatus.running) "Siap" else "Off",
                    dotColor = if (iadbStatus.isReady) YttaSuccess else if (iadbStatus.running) YttaWarning else YttaError,
                    modifier = Modifier.clickable { onNavigate(NavRoute.AccessManager) }
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            GlassCard(modifier = Modifier.weight(1f)) {
                Text("RAM Tersedia", color = YttaTextSecondary, fontSize = 11.sp)
                Text(
                    text = String.format("%.1f / %.1f GB", availRamGb, totalRamGb),
                    color = YttaNeonBlue,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            GlassCard(modifier = Modifier.weight(1f)) {
                Text("Refresh Rate", color = YttaTextSecondary, fontSize = 11.sp)
                Text(
                    text = if (refreshRate > 0) "$refreshRate Hz" else "N/A",
                    color = YttaElectricViolet,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        GlassCard {
            Text(
                text = "BOOST NOW ENGINE",
                color = YttaTextPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = if (active == AccessBackend.NONE) {
                    "Hubungkan iAdb atau Shizuku di Access Manager dulu sebelum menjalankan optimasi."
                } else {
                    "Akses aktif via ${active.label}. Engine penuh dirakit di Tahap 9."
                },
                color = YttaTextSecondary,
                fontSize = 12.sp
            )
            Spacer(modifier = Modifier.height(12.dp))
            NeonGradientButton(
                text = if (active == AccessBackend.NONE) "HUBUNGKAN AKSES DULU" else "BUKA ACCESS MANAGER",
                onClick = { onNavigate(NavRoute.AccessManager) }
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            GlassCard(
                modifier = Modifier
                    .weight(1f)
                    .clickable { onNavigate(NavRoute.SkinMlbb) }
            ) {
                Text("Skin MLBB", color = YttaNeonBlue, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Text("Pasang skrip .zip + Backup", color = YttaTextSecondary, fontSize = 11.sp)
            }
            GlassCard(
                modifier = Modifier
                    .weight(1f)
                    .clickable { onNavigate(NavRoute.AccessManager) }
            ) {
                Text("Access Manager", color = YttaElectricViolet, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Text("Aktif: ${active.label}", color = YttaTextSecondary, fontSize = 11.sp)
            }
        }

        GlassCard(fillColor = Color(0xCC05030C)) {
            Text(
                text = "Execution Console • Live",
                color = YttaNeonBlue,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = if (logs.isEmpty()) "[INFO] YTTA BOOSTER initialized." else logs.takeLast(6).joinToString("\n"),
                color = Color(0xFFD8B4FE),
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace
            )
        }
    }
}
