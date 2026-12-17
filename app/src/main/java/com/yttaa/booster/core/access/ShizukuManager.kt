package com.yttaa.booster.core.access

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.IBinder
import com.yttaa.booster.BuildConfig
import com.yttaa.booster.IShizukuUserService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import rikka.shizuku.Shizuku

class ShizukuManager(
    private val context: Context,
    private val onLog: (String) -> Unit
) {
    private val permissionRequestCode = 101
    private var service: IShizukuUserService? = null
    private var userServiceArgs: Shizuku.UserServiceArgs? = null
    private var listenersRegistered = false

    private val _status = MutableStateFlow(BackendStatus())
    val status: StateFlow<BackendStatus> = _status.asStateFlow()

    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
            if (binder != null && binder.pingBinder()) {
                service = IShizukuUserService.Stub.asInterface(binder)
                onLog("[SUCCESS] Shizuku UserService terhubung.")
                refreshStatus("Shizuku UserService aktif")
            } else {
                service = null
                onLog("[ERROR] Shizuku binder kosong atau mati.")
                refreshStatus("Binder tidak valid")
            }
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            service = null
            onLog("[WARNING] Shizuku UserService terputus.")
            refreshStatus("Service terputus")
        }
    }

    private val binderReceivedListener = Shizuku.OnBinderReceivedListener {
        onLog("[INFO] Shizuku binder diterima.")
        refreshStatus("Binder diterima")
    }

    private val binderDeadListener = Shizuku.OnBinderDeadListener {
        service = null
        onLog("[WARNING] Shizuku server mati / terputus.")
        refreshStatus("Server Shizuku mati")
    }

    private val permissionResultListener =
        Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
            if (requestCode == permissionRequestCode) {
                if (grantResult == PackageManager.PERMISSION_GRANTED) {
                    onLog("[SUCCESS] Izin Shizuku diberikan.")
                    bindService()
                } else {
                    onLog("[BLOCKED] Izin Shizuku ditolak oleh pengguna.")
                    refreshStatus("Izin ditolak")
                }
            }
        }

    fun registerListeners() {
        if (listenersRegistered) return
        try {
            Shizuku.addBinderReceivedListener(binderReceivedListener)
            Shizuku.addBinderDeadListener(binderDeadListener)
            Shizuku.addRequestPermissionResultListener(permissionResultListener)
            listenersRegistered = true
        } catch (t: Throwable) {
            onLog("[ERROR] Gagal daftar listener Shizuku: ${t.message}")
        }
    }

    fun isInstalled(): Boolean {
        return try {
            context.packageManager.getPackageInfo("moe.shizuku.privileged.api", 0)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun refreshStatus(note: String? = null): BackendStatus {
        val installed = isInstalled()
        val running = try {
            Shizuku.pingBinder()
        } catch (_: Throwable) {
            false
        }
        val granted = try {
            running && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        } catch (_: Throwable) {
            false
        }
        val bound = try {
            service != null && (service?.asBinder()?.pingBinder() == true)
        } catch (_: Throwable) {
            service = null
            false
        }

        val message = note ?: when {
            !installed -> "Aplikasi Shizuku belum terpasang"
            !running -> "Server Shizuku belum aktif"
            !granted -> "Izin Shizuku belum diberikan"
            !bound -> "Izin siap, belum bind UserService"
            else -> "Siap mengeksekusi perintah shell"
        }

        return BackendStatus(
            installed = installed,
            running = running,
            permissionGranted = granted,
            serviceBound = bound,
            lastMessage = message
        ).also { _status.value = it }
    }

    fun connect() {
        registerListeners()
        onLog("[INFO] Memeriksa Shizuku...")
        val current = refreshStatus()
        if (!current.installed) {
            onLog("[WARNING] Aplikasi Shizuku (moe.shizuku.privileged.api) belum terpasang.")
            return
        }
        if (!current.running) {
            onLog("[WARNING] Shizuku server belum jalan. Buka app Shizuku & Start.")
            return
        }
        if (!current.permissionGranted) {
            try {
                onLog("[RUNNING] Meminta izin Shizuku...")
                Shizuku.requestPermission(permissionRequestCode)
            } catch (t: Throwable) {
                onLog("[ERROR] Gagal meminta izin Shizuku: ${t.message}")
            }
            return
        }
        bindService()
    }

    private fun bindService() {
        if (service != null) {
            refreshStatus("UserService sudah aktif")
            return
        }
        try {
            val args = Shizuku.UserServiceArgs(
                ComponentName(BuildConfig.APPLICATION_ID, ShizukuUserService::class.java.name)
            )
                .daemon(false)
                .processNameSuffix("shizuku_service")
                .debuggable(BuildConfig.DEBUG)
                .version(BuildConfig.VERSION_CODE)

            userServiceArgs = args
            onLog("[RUNNING] Menghubungkan Shizuku UserService...")
            Shizuku.bindUserService(args, serviceConnection)
        } catch (t: Throwable) {
            service = null
            onLog("[ERROR] Gagal bind Shizuku UserService: ${t.message}")
            refreshStatus("Gagal bind service")
        }
    }

    fun exec(command: String): CommandResult {
        val start = System.currentTimeMillis()
        val s = service
        if (s == null || !s.asBinder().pingBinder()) {
            return CommandResult(
                success = false,
                exitCode = -1,
                stdout = "",
                stderr = "Shizuku UserService belum terhubung",
                backendUsed = AccessBackend.SHIZUKU,
                durationMs = System.currentTimeMillis() - start
            )
        }
        return try {
            val raw = s.execCommand(command)
            val exitPart = raw.substringBefore("\n---OUT---\n").toIntOrNull() ?: -1
            val afterOut = raw.substringAfter("\n---OUT---\n", "")
            val stdout = afterOut.substringBefore("\n---ERR---\n")
            val stderr = afterOut.substringAfter("\n---ERR---\n", "")
            CommandResult(
                success = exitPart == 0,
                exitCode = exitPart,
                stdout = stdout.trim(),
                stderr = stderr.trim(),
                backendUsed = AccessBackend.SHIZUKU,
                durationMs = System.currentTimeMillis() - start
            )
        } catch (t: Throwable) {
            service = null
            refreshStatus("Koneksi terputus saat eksekusi")
            CommandResult(
                success = false,
                exitCode = -1,
                stdout = "",
                stderr = t.message ?: "Error tidak diketahui",
                backendUsed = AccessBackend.SHIZUKU,
                durationMs = System.currentTimeMillis() - start
            )
        }
    }

    fun disconnect() {
        try {
            userServiceArgs?.let { Shizuku.unbindUserService(it, serviceConnection, true) }
        } catch (_: Throwable) {
        } finally {
            service = null
            refreshStatus("Diputus manual")
        }
    }
}
