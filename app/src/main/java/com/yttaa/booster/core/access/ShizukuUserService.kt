package com.yttaa.booster.core.access

import android.content.Context
import androidx.annotation.Keep
import com.yttaa.booster.IShizukuUserService
import kotlin.system.exitProcess

class ShizukuUserService() : IShizukuUserService.Stub() {

    @Keep
    constructor(context: Context) : this()

    override fun destroy() {
        exitProcess(0)
    }

    override fun exit() {
        destroy()
    }

    override fun execCommand(command: String?): String {
        if (command.isNullOrBlank()) {
            return "1\n---OUT---\n\n---ERR---\nCommand kosong"
        }
        return try {
            val process = ProcessBuilder("sh", "-c", command).start()
            val stdout = process.inputStream.bufferedReader().readText()
            val stderr = process.errorStream.bufferedReader().readText()
            val exitCode = process.waitFor()
            "$exitCode\n---OUT---\n$stdout\n---ERR---\n$stderr"
        } catch (t: Throwable) {
            "-1\n---OUT---\n\n---ERR---\n${t.message ?: t::class.java.simpleName}"
        }
    }
}
