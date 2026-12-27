package io.github.motzarello.lumino.shizuku

import android.Manifest
import kotlin.system.exitProcess

/** Eseguito da Shizuku in un processo separato, con l'identità dell'utente shell. */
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
