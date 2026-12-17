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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yttaa.booster.core.access.AccessBackend
import com.yttaa.booster.core.access.DualAccessManager
import com.yttaa.booster.ui.theme.GlassCard
import com.yttaa.booster.ui.theme.NeonGradientButton
import com.yttaa.booster.ui.theme.StatusPill
import com.yttaa.booster.ui.theme.YttaNeonBlue
import com.yttaa.booster.ui.theme.YttaSuccess
import com.yttaa.booster.ui.theme.YttaTextPrimary
import com.yttaa.booster.ui.theme.YttaTextSecondary
import com.yttaa.booster.ui.theme.YttaWarning
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipInputStream

private const val MLBB_ASSETS =
    "/storage/emulated/0/Android/data/com.mobile.legends/files/dragon2017/assets"
private const val BACKUP_DIR = "/storage/emulated/0/Download/YTTA_Backup"

@Composable
fun SkinMlbbScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val iadb by DualAccessManager.iadbStatus.collectAsState()
    val shizuku by DualAccessManager.shizukuStatus.collectAsState()
    val active = DualAccessManager.activeBackend()

    var selectedZipUri by remember { mutableStateOf<Uri?>(null) }
    var busy by remember { mutableStateOf(false) }
    var logText by remember { mutableStateOf("[INFO] Skin MLBB siap. Hubungkan iAdb/Shizuku lalu pilih file .zip.") }

    val zipPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            selectedZipUri = uri
            logText += "\n[INFO] File dipilih: ${uri.lastPathSegment ?: uri}"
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
                label = "Akses",
                value = if (active == AccessBackend.NONE) {
                    if (iadb.running || shizuku.running) "Belum Bind" else "Belum Terhubung"
                } else {
                    active.label
                },
                dotColor = if (active == AccessBackend.NONE) YttaWarning else YttaSuccess
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text("Target: $MLBB_ASSETS/", color = YttaTextSecondary, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
            Text("Backup: $BACKUP_DIR/", color = YttaTextSecondary, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
        }

        GlassCard {
            Text(
                text = selectedZipUri?.lastPathSegment ?: "Belum ada skrip .zip dipilih",
                color = YttaTextPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedButton(
                onClick = { zipPicker.launch(arrayOf("application/zip", "application/octet-stream")) },
                enabled = !busy,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Pilih File Skrip .zip", color = YttaNeonBlue)
            }
            Spacer(modifier = Modifier.height(10.dp))
            NeonGradientButton(
                text = if (busy) "MEMPROSES..." else "PASANG SKRIP SEKARANG",
                enabled = !busy && selectedZipUri != null && active != AccessBackend.NONE,
                onClick = {
                    val uri = selectedZipUri ?: return@NeonGradientButton
                    busy = true
                    scope.launch(Dispatchers.IO) {
                        val resultLog = StringBuilder()
                        try {
                            val stageDir = File(context.getExternalFilesDir(null), "skin_stage")
                            if (stageDir.exists()) stageDir.deleteRecursively()
                            stageDir.mkdirs()

                            val extractedFiles = mutableListOf<String>()
                            context.contentResolver.openInputStream(uri)?.use { input ->
                                ZipInputStream(input).use { zis ->
                                    var entry = zis.nextEntry
                                    while (entry != null) {
                                        if (!entry.isDirectory && !entry.name.contains("..")) {
                                            val cleanName = entry.name.removePrefix("/")
                                                .substringAfter("assets/", entry.name.removePrefix("/"))
                                            val outFile = File(stageDir, cleanName)
                                            outFile.parentFile?.mkdirs()
                                            FileOutputStream(outFile).use { fos -> zis.copyTo(fos) }
                                            extractedFiles.add(cleanName)
                                        }
                                        zis.closeEntry()
                                        entry = zis.nextEntry
                                    }
                                }
                            }

                            if (extractedFiles.isEmpty()) {
                                resultLog.append("\n[ERROR] File .zip kosong atau gagal dibaca.")
                            } else {
                                resultLog.append("\n[RUNNING] Menyiapkan backup & memasang ${extractedFiles.size} file...")
                                val cmd = buildString {
                                    append("mkdir -p \"$BACKUP_DIR/files\" && touch \"$BACKUP_DIR/added_files.txt\" && ")
                                    for (rel in extractedFiles) {
                                        val src = "${stageDir.absolutePath}/$rel"
                                        val dst = "$MLBB_ASSETS/$rel"
                                        val bak = "$BACKUP_DIR/files/$rel"
                                        append("mkdir -p \"$(dirname \"$dst\")\" && ")
                                        append("if [ -f \"$dst\" ] && [ ! -f \"$bak\" ]; then mkdir -p \"$(dirname \"$bak\")\" && cp -f \"$dst\" \"$bak\"; ")
                                        append("elif [ ! -f \"$dst\" ]; then grep -qxF \"$rel\" \"$BACKUP_DIR/added_files.txt\" || echo \"$rel\" >> \"$BACKUP_DIR/added_files.txt\"; fi && ")
                                        append("cp -f \"$src\" \"$dst\" && ")
                                    }
                                    append("echo DONE_SKIN")
                                }
                                val res = DualAccessManager.exec(cmd)
                                if (res.success && res.stdout.contains("DONE_SKIN")) {
                                    resultLog.append("\n[SUCCESS] ${extractedFiles.size} file skin terpasang & dibackup!")
                                } else {
                                    resultLog.append("\n[ERROR] Gagal: ${res.stderr.ifBlank { res.stdout }}")
                                }
                            }
                            stageDir.deleteRecursively()
                        } catch (t: Throwable) {
                            resultLog.append("\n[ERROR] ${t.message}")
                        }
                        withContext(Dispatchers.Main) {
                            logText += resultLog.toString()
                            busy = false
                        }
                    }
                }
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(
                enabled = !busy && active != AccessBackend.NONE,
                onClick = {
                    busy = true
                    scope.launch(Dispatchers.IO) {
                        val cmd = "if [ -d \"$BACKUP_DIR/files\" ]; then cp -rf \"$BACKUP_DIR/files/.\" \"$MLBB_ASSETS/\"; fi && " +
                            "if [ -f \"$BACKUP_DIR/added_files.txt\" ]; then while IFS= read -r line; do [ -n \"\$line\" ] && rm -f \"$MLBB_ASSETS/\$line\"; done < \"$BACKUP_DIR/added_files.txt\"; fi && " +
                            "rm -rf \"$BACKUP_DIR\" && echo RESTORE_OK"
                        val res = DualAccessManager.exec(cmd)
                        withContext(Dispatchers.Main) {
                            logText += if (res.success && res.stdout.contains("RESTORE_OK")) {
                                "\n[SUCCESS] Skin original dipulihkan & file skrip tambahan dihapus."
                            } else {
                                "\n[ERROR] Gagal restore: ${res.stderr.ifBlank { res.stdout }}"
                            }
                            busy = false
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Restore Original", color = YttaTextPrimary)
            }
        }

        GlassCard(fillColor = Color(0xCC05030C)) {
            Text("Skin MLBB Console", color = YttaNeonBlue, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(6.dp))
            Text(logText, color = Color(0xFFD8B4FE), fontSize = 10.sp, fontFamily = FontFamily.Monospace)
        }
    }
}
