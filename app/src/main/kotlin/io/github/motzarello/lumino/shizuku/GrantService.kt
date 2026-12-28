package io.github.motzarello.lumino.shizuku

import kotlin.system.exitProcess

/** Run by Shizuku in a separate process, as the shell user. */
class GrantService : IGrantService.Stub() {
    override fun destroy() {
        exitProcess(0)
    }

    override fun grant(packageName: String, permission: String): Int {
        val process = ProcessBuilder("pm", "grant", packageName, permission)
            .redirectErrorStream(true)
            .start()
        process.inputStream.use { it.readBytes() }
        return process.waitFor()
    }
}
