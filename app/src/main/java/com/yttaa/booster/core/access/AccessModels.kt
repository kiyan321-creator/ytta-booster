package com.yttaa.booster.core.access

enum class AccessMode(val label: String) {
    AUTO("AUTO MODE"),
    SHIZUKU_ONLY("SHIZUKU ONLY"),
    IADB_ONLY("IADB ONLY")
}

enum class AccessBackend(val label: String) {
    NONE("Tidak Terhubung"),
    SHIZUKU("Shizuku"),
    IADB("iAdb")
}

data class BackendStatus(
    val installed: Boolean = false,
    val running: Boolean = false,
    val permissionGranted: Boolean = false,
    val serviceBound: Boolean = false,
    val lastMessage: String = "Belum diperiksa"
) {
    val isReady: Boolean
        get() = running && permissionGranted && serviceBound
}

data class CommandResult(
    val success: Boolean,
    val exitCode: Int,
    val stdout: String,
    val stderr: String,
    val backendUsed: AccessBackend,
    val durationMs: Long = 0L
)
