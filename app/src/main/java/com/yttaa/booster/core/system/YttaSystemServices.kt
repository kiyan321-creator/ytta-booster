package com.yttaa.booster.core.system

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.provider.Settings
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.yttaa.booster.MainActivity
import com.yttaa.booster.core.access.AccessBackend
import com.yttaa.booster.core.access.DualAccessManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

object PersistentStore {
    private const val PREF = "ytta_persistent_store"
    private const val KEY_SNAPSHOTS = "snapshots_json"
    private const val KEY_PRESET_FREEZE = "preset_freeze_pkgs"
    private const val KEY_ACTIVE_SKIN = "active_skin_name"
    private const val KEY_SKIN_HISTORY = "skin_history_json"
    private const val KEY_LAST_DND_SET = "last_dnd_changed"
    private const val KEY_LAST_BRIGHTNESS_MODE = "last_brightness_mode"
    private const val KEY_KEEP_ALIVE_ENABLED = "keep_alive_enabled"

    private fun prefs(context: Context) = context.getSharedPreferences(PREF, Context.MODE_PRIVATE)

    fun saveSnapshot(context: Context, key: String, value: String) {
        val current = getSnapshots(context).toMutableMap()
        if (!current.containsKey(key)) {
            current[key] = value
            val obj = JSONObject()
            current.forEach { (k, v) -> obj.put(k, v) }
            prefs(context).edit().putString(KEY_SNAPSHOTS, obj.toString()).apply()
        }
        DualAccessManager.saveSnapshot(key, value)
    }

    fun getSnapshots(context: Context): Map<String, String> {
        val raw = prefs(context).getString(KEY_SNAPSHOTS, null) ?: return emptyMap()
        return try {
            val obj = JSONObject(raw)
            val map = linkedMapOf<String, String>()
            obj.keys().forEach { k -> map[k] = obj.optString(k, "") }
            map
        } catch (_: Throwable) {
            emptyMap()
        }
    }

    fun savePresetFreeze(context: Context, pkgs: Set<String>) {
        prefs(context).edit().putStringSet(KEY_PRESET_FREEZE, pkgs.toSet()).apply()
    }

    fun getPresetFreeze(context: Context): Set<String> =
        prefs(context).getStringSet(KEY_PRESET_FREEZE, emptySet())?.toSet() ?: emptySet()

    fun setDndChanged(context: Context, changed: Boolean) {
        prefs(context).edit().putBoolean(KEY_LAST_DND_SET, changed).apply()
    }

    fun isDndChanged(context: Context): Boolean = prefs(context).getBoolean(KEY_LAST_DND_SET, false)

    fun setLastBrightnessMode(context: Context, mode: String?) {
        prefs(context).edit().putString(KEY_LAST_BRIGHTNESS_MODE, mode).apply()
    }

    fun getLastBrightnessMode(context: Context): String? =
        prefs(context).getString(KEY_LAST_BRIGHTNESS_MODE, null)

    fun setKeepAliveEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_KEEP_ALIVE_ENABLED, enabled).apply()
    }

    fun isKeepAliveEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_KEEP_ALIVE_ENABLED, false)

    fun setActiveSkin(context: Context, name: String?) {
        prefs(context).edit().putString(KEY_ACTIVE_SKIN, name).apply()
    }

    fun getActiveSkin(context: Context): String =
        prefs(context).getString(KEY_ACTIVE_SKIN, "") ?: ""

    fun addSkinHistory(context: Context, entry: String) {
        val list = getSkinHistory(context).toMutableList()
        list.add(0, entry)
        val arr = JSONArray()
        list.take(15).forEach { arr.put(it) }
        prefs(context).edit().putString(KEY_SKIN_HISTORY, arr.toString()).apply()
    }

    fun getSkinHistory(context: Context): List<String> {
        val raw = prefs(context).getString(KEY_SKIN_HISTORY, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            List(arr.length()) { i -> arr.optString(i) }.filter { it.isNotBlank() }
        } catch (_: Throwable) {
            emptyList()
        }
    }

    fun restoreAllSettings(context: Context, unfreezePreset: Boolean = true): Pair<Int, Int> {
        val snaps = getSnapshots(context).ifEmpty { DualAccessManager.getSnapshots() }
        var ok = 0
        var total = 0
        snaps.forEach { (k, v) ->
            if (v.isNotBlank()) {
                total++
                val table = if (k.contains("refresh") || k == "pointer_speed") "system" else "global"
                if (DualAccessManager.exec("settings put $table $k $v").success) ok++
            }
        }
        if (isDndChanged(context)) {
            total++
            if (DualAccessManager.exec("cmd notification set_dnd off").success) ok++
            setDndChanged(context, false)
        }
        getLastBrightnessMode(context)?.let { prev ->
            if (prev.isNotBlank() && prev != "null") {
                total++
                if (DualAccessManager.exec("settings put system screen_brightness_mode $prev").success) ok++
            }
            setLastBrightnessMode(context, null)
        }
        if (unfreezePreset) {
            getPresetFreeze(context).forEach { pkg -> DualAccessManager.exec("pm unsuspend $pkg") }
        }
        return ok to total
    }
}

object BoostNotificationHelper {
    private const val CHANNEL_ID = "ytta_boost_channel"
    private const val NOTIF_ID = 7701
    const val ACTION_RESTORE_BOOST = "com.yttaa.booster.ACTION_RESTORE_BOOST"

    fun showBoostActive(context: Context, gameLabel: String) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "YTTA Boost Status", NotificationManager.IMPORTANCE_LOW)
        )
        val restorePending = PendingIntent.getBroadcast(
            context, 101,
            Intent(context, BoostRestoreReceiver::class.java).apply { action = ACTION_RESTORE_BOOST },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val openPending = PendingIntent.getActivity(
            context, 102,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notif = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle("YTTA Boost Aktif • $gameLabel")
            .setContentText("Ketuk 'Selesai Main' untuk restore pengaturan awal.")
            .setOngoing(true)
            .setContentIntent(openPending)
            .addAction(0, "Selesai Main (Restore)", restorePending)
            .build()
        try {
            nm.notify(NOTIF_ID, notif)
        } catch (_: SecurityException) {
        }
    }

    fun cancel(context: Context) {
        (context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).cancel(NOTIF_ID)
    }
}

class BoostRestoreReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != BoostNotificationHelper.ACTION_RESTORE_BOOST) return
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            val (ok, total) = try {
                PersistentStore.restoreAllSettings(context, unfreezePreset = true)
            } catch (_: Throwable) {
                0 to 0
            }
            BoostNotificationHelper.cancel(context)
            withContext(Dispatchers.Main) {
                Toast.makeText(
                    context,
                    if (total > 0) "Restore selesai ($ok/$total)" else "Notifikasi ditutup.",
                    Toast.LENGTH_SHORT
                ).show()
                pending.finish()
            }
        }
    }
}

class YttaKeepAliveService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            isServiceActive = false
            PersistentStore.setKeepAliveEnabled(this, false)
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "YTTA Background Service", NotificationManager.IMPORTANCE_LOW)
        )

        val stopPending = PendingIntent.getService(
            this, 301,
            Intent(this, YttaKeepAliveService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val openPending = PendingIntent.getActivity(
            this, 302,
            Intent(this, MainActivity::class.java).apply {
                this.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notif = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_charging)
            .setContentTitle("YTTA BOOSTER aktif di latar belakang")
            .setContentText("Mode Keep-Alive aktif selama bermain game.")
            .setOngoing(true)
            .setContentIntent(openPending)
            .addAction(0, "Matikan", stopPending)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIF_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIF_ID, notif)
        }

        isServiceActive = true
        PersistentStore.setKeepAliveEnabled(this, true)
        return START_STICKY
    }

    override fun onDestroy() {
        isServiceActive = false
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL_ID = "ytta_keep_alive_channel"
        private const val NOTIF_ID = 7702
        const val ACTION_STOP = "com.yttaa.booster.ACTION_STOP_KEEP_ALIVE"

        @Volatile
        var isServiceActive: Boolean = false
            private set

        fun start(context: Context) {
            val intent = Intent(context, YttaKeepAliveService::class.java)
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            PersistentStore.setKeepAliveEnabled(context, false)
            context.stopService(Intent(context, YttaKeepAliveService::class.java))
            isServiceActive = false
        }

        fun isBatteryIgnored(context: Context): Boolean {
            val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
            return pm.isIgnoringBatteryOptimizations(context.packageName)
        }

        fun requestIgnoreBattery(context: Context) {
            try {
                val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                    data = Uri.parse("package:${context.packageName}")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
            } catch (_: Throwable) {
                try {
                    val fallback = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(fallback)
                } catch (_: Throwable) {
                }
            }
        }
    }
}

class YttaBoostTileService : TileService() {
    override fun onStartListening() {
        super.onStartListening()
        qsTile?.apply {
            label = "YTTA Boost"
            state = Tile.STATE_INACTIVE
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                subtitle = if (DualAccessManager.activeBackend() == AccessBackend.NONE) "Tap buka app" else "RAM & Cache"
            }
            updateTile()
        }
    }

    override fun onClick() {
        super.onClick()
        if (DualAccessManager.activeBackend() == AccessBackend.NONE) {
            val launch = Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                val pi = PendingIntent.getActivity(
                    this, 201, launch,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                startActivityAndCollapse(pi)
            } else {
                @Suppress("DEPRECATION")
                startActivityAndCollapse(launch)
            }
            return
        }

        qsTile?.apply {
            state = Tile.STATE_ACTIVE
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) subtitle = "Boosting..."
            updateTile()
        }

        CoroutineScope(Dispatchers.IO).launch {
            DualAccessManager.exec("am kill-all")
            DualAccessManager.exec("pm trim-caches 999999999999")
            withContext(Dispatchers.Main) {
                qsTile?.apply {
                    state = Tile.STATE_INACTIVE
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) subtitle = "Selesai!"
                    updateTile()
                }
                Toast.makeText(this@YttaBoostTileService, "YTTA Boost: RAM & Cache dibersihkan!", Toast.LENGTH_SHORT).show()
            }
        }
    }
}
