package com.yttaa.booster.core.access

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.Build
import android.os.IBinder
import com.iadb.Iadb
import com.yttaa.booster.BuildConfig
import com.yttaa.booster.IIadbUserService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class IADBManager(
    private val context: Context,
    private val onLog: (String) -> Unit
) {
    private val permissionRequestCode = 201
    private var service: IIadbUserService? = null
    private var userServiceArgs: Iadb.UserServiceArgs? = null
    private var listenersRegistered = false

    private val _status = MutableStateFlow(BackendStatus())
    val status: StateFlow<BackendStatus> = _status.asStateFlow()

    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
            if (binder != null && binder.pingBinder()) {
                service = IIadbUserService.Stub.asInterface(binder)
                onLog("[SUCCESS] iAdb UserService terhubung.")
                refreshStatus("iAdb UserService aktif")
            } else {
                service = null
                onLog("[ERROR] iAdb binder kosong atau mati.")
                refreshStatus("Binder tidak valid")
            }
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            service = null
            onLog("[WARNING] iAdb UserService terputus.")
            refreshStatus("Service terputus")
        }
    }

    private val binderReceivedListener = Iadb.OnBinderReceivedListener {
        onLog("[INFO] iAdb binder diterima.")
        refreshStatus("Binder diterima")
    }

    private val binderDeadListener = Iadb.OnBinderDeadListener {
        service = null
        onLog("[WARNING] iAdb server mati / terputus.")
        refreshStatus("Server iAdb mati")
    }

    private val permissionResultListener =
        Iadb.OnRequestPermissionResultListener { requestCode, grantResult ->
            if (requestCode == permissionRequestCode) {
                if (grantResult == PackageManager.PERMISSION_GRANTED) {
                    onLog("[SUCCESS] Izin iAdb diberikan.")
                    bindService()
                } else {
                    onLog("[BLOCKED] Izin iAdb ditolak oleh pengguna.")
                    refreshStatus("Izin ditolak")
                }
            }
        }

    fun registerListeners() {
        if (listenersRegistered) return
        try {
            Iadb.addBinderReceivedListener(binderReceivedListener)
            Iadb.addBinderDeadListener(binderDeadListener)
            Iadb.addRequestPermissionResultListener(permissionResultListener)
            listenersRegistered = true
        } catch (t: Throwable) {
            onLog("[ERROR] Gagal daftar listener iAdb: ${t.message}")
        }
    }

    fun isInstalled(): Boolean {
        return try {
            context.packageManager.getPackageInfo("com.iadb.helper", 0)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun refreshStatus(note: String? = null): BackendStatus {
        val installed = isInstalled()
        val running = try {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && Iadb.pingBinder()
        } catch (_: Throwable) {
            false
        }
        val granted = try {
            running && Iadb.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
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
            !installed -> "Aplikasi iAdb belum terpasang"
            !running -> "Server iAdb belum aktif (aktifkan Wireless Debugging)"
            !granted -> "Izin iAdb belum diberikan"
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
        onLog("[INFO] Memeriksa iAdb...")
        val current = refreshStatus()
        if (!current.installed) {
            onLog("[WARNING] Aplikasi iAdb (com.iadb.helper) belum terpasang.")
            return
        }
        if (!current.running) {
            onLog("[WARNING] iAdb server belum jalan. Buka app iAdb & hubungkan Wireless Debugging.")
            return
        }
        if (!current.permissionGranted) {
            try {
                onLog("[RUNNING] Meminta izin iAdb...")
                Iadb.requestPermission(permissionRequestCode)
            } catch (t: Throwable) {
                onLog("[ERROR] Gagal meminta izin iAdb: ${t.message}")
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
            val args = Iadb.UserServiceArgs(
                ComponentName(BuildConfig.APPLICATION_ID, IadbUserService::class.java.name)
            )
                .daemon(false)
                .processNameSuffix("iadb_service")
                .debuggable(BuildConfig.DEBUG)
                .version(BuildConfig.VERSION_CODE)

            userServiceArgs = args
            onLog("[RUNNING] Menghubungkan iAdb UserService...")
            Iadb.bindUserService(args, serviceConnection)
        } catch (t: Throwable) {
            service = null
            onLog("[ERROR] Gagal bind iAdb UserService: ${t.message}")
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
                stderr = "iAdb UserService belum terhubung",
                backendUsed = AccessBackend.IADB,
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
                backendUsed = AccessBackend.IADB,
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
                backendUsed = AccessBackend.IADB,
                durationMs = System.currentTimeMillis() - start
            )
        }
    }

    fun disconnect() {
        try {
            userServiceArgs?.let { Iadb.unbindUserService(it, serviceConnection, true) }
        } catch (_: Throwable) {
        } finally {
            service = null
            refreshStatus("Diputus manual")
        }
    }
}
