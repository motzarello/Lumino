package io.github.motzarello.lumino.shizuku

import android.Manifest
import kotlin.system.exitProcess

/** Run by Shizuku in a separate process, as the shell user. */
class GrantService : IGrantService.Stub() {
    override fun destroy() {
        exitProcess(0)
    }

    override fun grantWriteSecureSettings(packageName: String): Int {
        val process = ProcessBuilder("pm", "grant", packageName, Manifest.permission.WRITE_SECURE_SETTINGS)
            .redirectErrorStream(true)
            .start()
        process.inputStream.use { it.readBytes() }
        return process.waitFor()
    }
}
