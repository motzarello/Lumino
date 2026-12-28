package io.github.motzarello.lumino.automation

import io.github.motzarello.lumino.profiles.SwitchResult
import java.io.IOException

/**
 * Follows the app in front and asks for its lights.
 *
 * @param own package of Lumino. While it is in front nothing changes: its screens show the lights in use.
 * @param opened apps that came to the front since the last call, the latest at the end.
 */
class AppFollower(
    private val own: String,
    private val opened: () -> List<String>,
    private val switchTo: suspend (String) -> SwitchResult,
) {
    /** The app that still has to get its lights. */
    private var waiting: String? = null

    suspend fun check() {
        opened().lastOrNull { it !in passing }?.let { waiting = it.takeUnless { app -> app == own } }
        val app = waiting ?: return
        val result = try {
            switchTo(app)
        } catch (_: IOException) {
            SwitchResult.WAITING
        }
        if (result == SwitchResult.DONE) waiting = null
    }

    private companion object {
        /** They open for a moment above an app, which is still the one in use. */
        val passing = setOf(
            "android",
            "com.android.intentresolver",
            "com.android.permissioncontroller",
            "com.android.systemui",
            "com.google.android.permissioncontroller",
        )
    }
}
