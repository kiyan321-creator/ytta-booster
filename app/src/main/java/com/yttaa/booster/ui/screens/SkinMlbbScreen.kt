package com.yttaa.booster.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yttaa.booster.ui.theme.GlassCard
import com.yttaa.booster.ui.theme.NeonGradientButton
import com.yttaa.booster.ui.theme.StatusPill
import com.yttaa.booster.ui.theme.YttaNeonBlue
import com.yttaa.booster.ui.theme.YttaTextPrimary
import com.yttaa.booster.ui.theme.YttaTextSecondary
import com.yttaa.booster.ui.theme.YttaWarning

private const val MLBB_TARGET_PATH =
    "/storage/emulated/0/Android/data/com.mobile.legends/files/dragon2017/assets/"
private const val YTTA_BACKUP_PATH =
    "/storage/emulated/0/Download/YTTA_Backup/"

@Composable
fun SkinMlbbScreen() {
    var selectedZipUri by remember { mutableStateOf<Uri?>(null) }
    var statusLog by remember {
        mutableStateOf(
            "[INFO] Modul Skin MLBB siap.\n" +
                "[INFO] Target: $MLBB_TARGET_PATH\n" +
                "[INFO] Backup: $YTTA_BACKUP_PATH\n" +
                "[WARNING] Menunggu Dual Access Manager (Tahap 4) untuk eksekusi ekstraksi Shizuku/iAdb."
        )
    }

    val zipPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            selectedZipUri = uri
            statusLog += "\n[INFO] File .zip dipilih: ${uri.lastPathSegment ?: uri}"
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "PASANG SKRIP SKIN MLBB",
            color = YttaNeonBlue,
            fontSize = 18.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 1.sp
        )

        GlassCard {
            StatusPill(
                label = "Akses Shell",
                value = "Belum terhubung (Tahap 4)",
                dotColor = YttaWarning
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "Jalur Target MLBB",
                color = YttaTextPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = MLBB_TARGET_PATH,
                color = YttaTextSecondary,
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Folder Backup Otomatis",
                color = YttaTextPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "${YTTA_BACKUP_PATH} (files/ + added_files.txt)",
                color = YttaTextSecondary,
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace
            )
        }

        GlassCard {
            Text(
                text = "File Skrip (.zip)",
                color = YttaTextPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = selectedZipUri?.toString() ?: "Belum ada file skrip dipilih.",
                color = YttaTextSecondary,
                fontSize = 12.sp
            )
            Spacer(modifier = Modifier.height(12.dp))
            OutlinedButton(
                onClick = { zipPicker.launch(arrayOf("application/zip", "application/octet-stream")) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Pilih File Skrip .zip", color = YttaNeonBlue)
            }
            Spacer(modifier = Modifier.height(10.dp))
            NeonGradientButton(
                text = "PASANG SKRIP (AKTIF DI TAHAP 4)",
                enabled = false,
                onClick = {}
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(
                onClick = {
                    statusLog += "\n[BLOCKED] Restore Original membutuhkan koneksi Shizuku/iAdb (Tahap 4)."
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Restore Original", color = YttaTextPrimary)
            }
        }

        GlassCard(fillColor = Color(0xCC05030C)) {
            Text(
                text = "Skin MLBB Console",
                color = YttaNeonBlue,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = statusLog,
                color = Color(0xFFD8B4FE),
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace
            )
        }
    }
}
