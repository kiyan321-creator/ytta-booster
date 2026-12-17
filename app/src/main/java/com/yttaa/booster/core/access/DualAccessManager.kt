package com.yttaa.booster.core.access

import android.content.Context
import android.os.Build
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object DualAccessManager {

    private var initialized = false
    private lateinit var iadbManager: IADBManager
    private lateinit var shizukuManager: ShizukuManager

    private val _accessMode = MutableStateFlow(AccessMode.AUTO)
    val accessMode: StateFlow<AccessMode> = _accessMode.asStateFlow()

    private val _logs = MutableStateFlow<List<String>>(emptyList())
    val logs: StateFlow<List<String>> = _logs.asStateFlow()

    private val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.getDefault())

    val iadbStatus: StateFlow<BackendStatus>
        get() = iadbManager.status

    val shizukuStatus: StateFlow<BackendStatus>
        get() = shizukuManager.status

    fun init(context: Context) {
        if (initialized) return
        val appContext = context.applicationContext
        iadbManager = IADBManager(appContext) { appendLog(it) }
        shizukuManager = ShizukuManager(appContext) { appendLog(it) }
        iadbManager.registerListeners()
        shizukuManager.registerListeners()
        initialized = true
        appendLog("[INFO] DualAccessManager initialized (Android ${Build.VERSION.RELEASE}).")
        refreshAll()
    }

    fun appendLog(message: String) {
        val line = "[${timeFormat.format(Date())}] $message"
        val current = _logs.value
        _logs.value = (current + line).takeLast(150)
    }

    fun clearLogs() {
        _logs.value = emptyList()
    }

    fun setAccessMode(mode: AccessMode) {
        _accessMode.value = mode
        appendLog("[INFO] Access Mode diubah ke: ${mode.label}")
    }

    fun refreshAll() {
        if (!initialized) return
        iadbManager.refreshStatus()
        shizukuManager.refreshStatus()
    }

    fun connectIadb() {
        if (!initialized) return
        iadbManager.connect()
    }

    fun connectShizuku() {
        if (!initialized) return
        shizukuManager.connect()
    }

    fun activeBackend(): AccessBackend {
        if (!initialized) return AccessBackend.NONE
        val iadbReady = iadbManager.status.value.isReady
        val shizukuReady = shizukuManager.status.value.isReady

        return when (_accessMode.value) {
            AccessMode.IADB_ONLY -> if (iadbReady) AccessBackend.IADB else AccessBackend.NONE
            AccessMode.SHIZUKU_ONLY -> if (shizukuReady) AccessBackend.SHIZUKU else AccessBackend.NONE
            AccessMode.AUTO -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    when {
                        iadbReady -> AccessBackend.IADB
                        shizukuReady -> AccessBackend.SHIZUKU
                        else -> AccessBackend.NONE
                    }
                } else {
                    when {
                        shizukuReady -> AccessBackend.SHIZUKU
                        iadbReady -> AccessBackend.IADB
                        else -> AccessBackend.NONE
                    }
                }
            }
        }
    }

    fun exec(command: String): CommandResult {
        if (!initialized) {
            return CommandResult(
                success = false,
                exitCode = -1,
                stdout = "",
                stderr = "DualAccessManager belum diinisialisasi",
                backendUsed = AccessBackend.NONE
            )
        }

        val backend = activeBackend()
        if (backend == AccessBackend.NONE) {
            appendLog("[BLOCKED] Tidak ada backend siap untuk: $command")
            return CommandResult(
                success = false,
                exitCode = -1,
                stdout = "",
                stderr = "Shizuku / iAdb belum terhubung",
                backendUsed = AccessBackend.NONE
            )
        }

        appendLog("[RUNNING] (${backend.label}) $command")
        val result = when (backend) {
            AccessBackend.IADB -> iadbManager.exec(command)
            AccessBackend.SHIZUKU -> shizukuManager.exec(command)
            AccessBackend.NONE -> return CommandResult(false, -1, "", "None", AccessBackend.NONE)
        }

        if (result.success) {
            appendLog("[SUCCESS] exit=0 (${result.durationMs}ms) ${result.stdout.take(120)}")
        } else {
            appendLog("[ERROR] exit=${result.exitCode} ${result.stderr.ifBlank { result.stdout }}")
        }
        return result
    }
}
