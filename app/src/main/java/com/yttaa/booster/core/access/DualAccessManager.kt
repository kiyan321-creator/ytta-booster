package com.yttaa.booster.core.access

import android.content.Context
import android.os.Build
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object DualAccessManager {

    private var initialized = false
    private var iadbManager: IADBManager? = null
    private var shizukuManager: ShizukuManager? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _accessMode = MutableStateFlow(AccessMode.AUTO)
    val accessMode: StateFlow<AccessMode> = _accessMode.asStateFlow()

    private val _iadbStatus = MutableStateFlow(BackendStatus(lastMessage = "Menunggu inisialisasi"))
    val iadbStatus: StateFlow<BackendStatus> = _iadbStatus.asStateFlow()

    private val _shizukuStatus = MutableStateFlow(BackendStatus(lastMessage = "Menunggu inisialisasi"))
    val shizukuStatus: StateFlow<BackendStatus> = _shizukuStatus.asStateFlow()

    private val _logs = MutableStateFlow<List<String>>(emptyList())
    val logs: StateFlow<List<String>> = _logs.asStateFlow()

    // Snapshot nilai awal untuk Restore Manager
    private val savedSnapshots = LinkedHashMap<String, String>()
    private val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.getDefault())

    fun init(context: Context) {
        if (initialized) return
        val appContext = context.applicationContext
        val iadb = IADBManager(appContext) { appendLog(it) }
        val shizuku = ShizukuManager(appContext) { appendLog(it) }
        iadbManager = iadb
        shizukuManager = shizuku
        iadb.registerListeners()
        shizuku.registerListeners()

        scope.launch { iadb.status.collect { _iadbStatus.value = it } }
        scope.launch { shizuku.status.collect { _shizukuStatus.value = it } }

        initialized = true
        appendLog("[INFO] DualAccessManager siap (Android ${Build.VERSION.RELEASE}).")
        refreshAll()
    }

    fun appendLog(message: String) {
        val line = "[${timeFormat.format(Date())}] $message"
        _logs.value = (_logs.value + line).takeLast(250)
    }

    fun clearLogs() {
        _logs.value = emptyList()
    }

    fun setAccessMode(mode: AccessMode) {
        _accessMode.value = mode
        appendLog("[INFO] Access Mode: ${mode.label}")
    }

    fun saveSnapshot(key: String, value: String) {
        if (!savedSnapshots.containsKey(key) && value.isNotBlank()) {
            savedSnapshots[key] = value
            appendLog("[INFO] Snapshot awal disimpan: $key = $value")
        }
    }

    fun getSnapshots(): Map<String, String> = savedSnapshots.toMap()

    fun refreshAll() {
        if (!initialized) return
        iadbManager?.refreshStatus()
        shizukuManager?.refreshStatus()
    }

    fun connectIadb() {
        if (!initialized) return
        iadbManager?.connect()
    }

    fun connectShizuku() {
        if (!initialized) return
        shizukuManager?.connect()
    }

    fun activeBackend(): AccessBackend {
        if (!initialized) return AccessBackend.NONE
        val iadbReady = _iadbStatus.value.isReady
        val shizukuReady = _shizukuStatus.value.isReady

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
            return CommandResult(false, -1, "", "DualAccessManager belum siap", AccessBackend.NONE)
        }
        val backend = activeBackend()
        if (backend == AccessBackend.NONE) {
            appendLog("[BLOCKED] Belum ada akses (iAdb/Shizuku) untuk: $command")
            return CommandResult(false, -1, "", "iAdb / Shizuku belum terhubung", AccessBackend.NONE)
        }

        appendLog("[RUNNING] (${backend.label}) $command")
        val result = when (backend) {
            AccessBackend.IADB -> iadbManager?.exec(command)
            AccessBackend.SHIZUKU -> shizukuManager?.exec(command)
            AccessBackend.NONE -> null
        } ?: CommandResult(false, -1, "", "Manager null", AccessBackend.NONE)

        if (result.success) {
            appendLog("[SUCCESS] exit=0 (${result.durationMs}ms) ${result.stdout.take(140)}")
        } else {
            appendLog("[ERROR] exit=${result.exitCode} ${result.stderr.ifBlank { result.stdout }.take(180)}")
        }
        return result
    }
}
