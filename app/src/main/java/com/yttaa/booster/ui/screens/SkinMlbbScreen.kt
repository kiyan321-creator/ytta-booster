package com.yttaa.booster.ui.screens

import android.net.Uri
import android.widget.Toast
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.yttaa.booster.core.system.PersistentStore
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipInputStream

private const val MLBB_ASSETS =
    "/storage/emulated/0/Android/data/com.mobile.legends/files/dragon2017/assets"
private const val BACKUP_DIR = "/storage/emulated/0/Download/YTTA_Backup"

private fun shQuote(s: String): String = "'" + s.replace("'", "'\"'\"'") + "'"

@Composable
fun SkinMlbbScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val iadb by DualAccessManager.iadbStatus.collectAsState()
    val shizuku by DualAccessManager.shizukuStatus.collectAsState()
    val active = DualAccessManager.activeBackend()

    var selectedZipUri by remember { mutableStateOf<Uri?>(null) }
    var activeSkin by remember { mutableStateOf(PersistentStore.getActiveSkin(context)) }
    var history by remember { mutableStateOf(PersistentStore.getSkinHistory(context)) }
    var busy by remember { mutableStateOf(false) }
    var showRestoreConfirm by remember { mutableStateOf(false) }
    var logText by remember { mutableStateOf("[INFO] Skin MLBB siap. Pilih file .zip lalu tekan Pasang Skrip.") }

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

        GlassCard(fillColor = Color(0xD90B0618)) {
            StatusPill(
                label = "Akses",
                value = if (active == AccessBackend.NONE) {
                    if (iadb.running || shizuku.running) "Belum Bind" else "Belum Terhubung"
                } else {
                    active.label
                },
                dotColor = if (active == AccessBackend.NONE) YttaWarning else YttaSuccess
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Skin Aktif: ${if (activeSkin.isBlank()) "Original / Belum ada" else activeSkin}",
                color = if (activeSkin.isBlank()) YttaTextSecondary else YttaNeonBlue,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text("Target: $MLBB_ASSETS/", color = YttaTextSecondary, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
            Text("Backup: $BACKUP_DIR/", color = YttaTextSecondary, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
        }

        GlassCard(fillColor = Color(0xD90B0618)) {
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
            ) { Text("Pilih File Skrip .zip", color = YttaNeonBlue) }
            Spacer(modifier = Modifier.height(10.dp))
            NeonGradientButton(
                text = if (busy) "MEMASANG SKRIP..." else "PASANG SKRIP SEKARANG",
                enabled = !busy && selectedZipUri != null && active != AccessBackend.NONE,
                onClick = {
                    val uri = selectedZipUri ?: return@NeonGradientButton
                    val skinName = uri.lastPathSegment?.substringAfterLast('/') ?: "skin.zip"
                    busy = true
                    logText += "\n[RUNNING] Mengekstrak file .zip..."
                    scope.launch(Dispatchers.IO) {
                        var msg = ""
                        var ok = false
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
                                            val raw = entry.name.removePrefix("/")
                                            val cleanName = raw.substringAfter("assets/", raw)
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
                                msg = "[ERROR] File .zip kosong atau gagal dibaca."
                            } else {
                                val scriptFile = File(stageDir, "install_skin.sh")
                                val sb = StringBuilder()
                                sb.appendLine("#!/system/bin/sh")
                                sb.appendLine("mkdir -p ${shQuote("$BACKUP_DIR/files")}")
                                sb.appendLine("touch ${shQuote("$BACKUP_DIR/added_files.txt")}")
                                sb.appendLine("COUNT=0")
                                for (rel in extractedFiles) {
                                    val src = "${stageDir.absolutePath}/$rel"
                                    val dst = "$MLBB_ASSETS/$rel"
                                    val bak = "$BACKUP_DIR/files/$rel"
                                    val qSrc = shQuote(src)
                                    val qDst = shQuote(dst)
                                    val qBak = shQuote(bak)
                                    val qRel = shQuote(rel)
                                    val qAdded = shQuote("$BACKUP_DIR/added_files.txt")
                                    sb.appendLine("mkdir -p \"\$(dirname $qDst)\"")
                                    sb.appendLine("if [ -f $qDst ] && [ ! -f $qBak ]; then mkdir -p \"\$(dirname $qBak)\"; cp -f $qDst $qBak; elif [ ! -f $qDst ]; then grep -qxF $qRel $qAdded || echo $qRel >> $qAdded; fi")
                                    sb.appendLine("cp -f $qSrc $qDst && COUNT=\$((COUNT+1))")
                                }
                                sb.appendLine("echo \"DONE_SKIN:\$COUNT\"")
                                scriptFile.writeText(sb.toString())

                                val res = DualAccessManager.exec("sh ${shQuote(scriptFile.absolutePath)}")
                                if (res.success && res.stdout.contains("DONE_SKIN:")) {
                                    val count = res.stdout.substringAfter("DONE_SKIN:").trim()
                                    ok = true
                                    val time = SimpleDateFormat("dd/MM HH:mm", Locale.getDefault()).format(Date())
                                    PersistentStore.setActiveSkin(context, skinName)
                                    PersistentStore.addSkinHistory(context, "[$time] $skinName ($count file)")
                                    msg = "[SUCCESS] $count / ${extractedFiles.size} file skin terpasang & dibackup!"
                                } else {
                                    msg = "[ERROR] Gagal: ${res.stderr.ifBlank { res.stdout }}"
                                }
                            }
                            stageDir.deleteRecursively()
                        } catch (t: Throwable) {
                            msg = "[ERROR] ${t.message}"
                        }
                        withContext(Dispatchers.Main) {
                            if (ok) {
                                activeSkin = PersistentStore.getActiveSkin(context)
                                history = PersistentStore.getSkinHistory(context)
                            }
                            logText += "\n$msg"
                            busy = false
                            Toast.makeText(
                                context,
                                if (ok) "Skin MLBB berhasil dipasang!" else "Gagal memasang skin, cek log.",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    }
                }
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(
                enabled = !busy && active != AccessBackend.NONE,
                onClick = { showRestoreConfirm = true },
                modifier = Modifier.fillMaxWidth()
            ) { Text("Restore Original", color = YttaTextPrimary) }
        }

        if (history.isNotEmpty()) {
            GlassCard(fillColor = Color(0xD90B0618)) {
                Text("Riwayat Skin Terpasang", color = YttaNeonBlue, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(6.dp))
                history.take(8).forEach { item ->
                    Text("• $item", color = YttaTextSecondary, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                }
            }
        }

        GlassCard(fillColor = Color(0xCC05030C)) {
            Text("Skin MLBB Console", color = YttaNeonBlue, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(6.dp))
            Text(logText, color = Color(0xFFD8B4FE), fontSize = 10.sp, fontFamily = FontFamily.Monospace)
        }
    }

    if (showRestoreConfirm) {
        AlertDialog(
            onDismissRequest = { showRestoreConfirm = false },
            containerColor = Color(0xFF120A24),
            title = { Text("Restore Skin Original?", color = YttaNeonBlue, fontWeight = FontWeight.Bold) },
            text = { Text("Semua file backup skin original akan dikembalikan dan file skrip tambahan dihapus.", color = YttaTextSecondary, fontSize = 13.sp) },
            confirmButton = {
                TextButton(onClick = {
                    showRestoreConfirm = false
                    busy = true
                    scope.launch(Dispatchers.IO) {
                        val cmd = "if [ -d ${shQuote("$BACKUP_DIR/files")} ]; then cp -rf ${shQuote("$BACKUP_DIR/files/.")} ${shQuote("$MLBB_ASSETS/")}; fi && " +
                            "if [ -f ${shQuote("$BACKUP_DIR/added_files.txt")} ]; then while IFS= read -r line; do [ -n \"\$line\" ] && rm -f \"$MLBB_ASSETS/\$line\"; done < ${shQuote("$BACKUP_DIR/added_files.txt")}; fi && " +
                            "rm -rf ${shQuote(BACKUP_DIR)} && echo RESTORE_OK"
                        val res = DualAccessManager.exec(cmd)
                        val ok = res.success && res.stdout.contains("RESTORE_OK")
                        if (ok) {
                            val time = SimpleDateFormat("dd/MM HH:mm", Locale.getDefault()).format(Date())
                            PersistentStore.setActiveSkin(context, null)
                            PersistentStore.addSkinHistory(context, "[$time] Restore Original")
                        }
                        withContext(Dispatchers.Main) {
                            if (ok) {
                                activeSkin = ""
                                history = PersistentStore.getSkinHistory(context)
                            }
                            logText += if (ok) {
                                "\n[SUCCESS] Skin original dipulihkan & file skrip tambahan dihapus."
                            } else {
                                "\n[ERROR] Gagal restore: ${res.stderr.ifBlank { res.stdout }}"
                            }
                            busy = false
                            Toast.makeText(context, if (ok) "Skin original dipulihkan!" else "Restore gagal, cek log.", Toast.LENGTH_SHORT).show()
                        }
                    }
                }) { Text("Ya, Restore", color = YttaNeonBlue, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showRestoreConfirm = false }) { Text("Batal", color = YttaTextSecondary) }
            }
        )
    }
}
