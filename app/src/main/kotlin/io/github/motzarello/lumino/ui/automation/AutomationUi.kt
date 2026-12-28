package io.github.motzarello.lumino.ui.automation

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap

/** [game] is what the app declares: the system may treat others as games too. */
@Immutable
class AppEntry(
    val packageName: String,
    val name: String,
    val icon: ImageBitmap?,
    val game: Boolean,
    /** Removed from the tablet after it was linked. */
    val missing: Boolean = false,
)

@Immutable
data class AppLink(val app: AppEntry, val profileId: String)

/** What the automation page shows. */
@Immutable
data class AutomationUi(
    val on: Boolean = false,
    /** Lumino may know which app is in front. */
    val usageAccess: Boolean = false,
    /** The user said that the settings of the system are done: Lumino cannot read them. */
    val backgroundConfirmed: Boolean = false,
    /** The system closed the service while automation was on. */
    val interrupted: Boolean = false,
    /** Shown by every app without a profile of its own. Null for the original lights. */
    val mainId: String? = null,
    val links: List<AppLink> = emptyList(),
    /** Every app that can be linked, by name. */
    val apps: List<AppEntry> = emptyList(),
) {
    val ready get() = usageAccess && backgroundConfirmed
}

interface AutomationActions {
    fun setOn(on: Boolean)
    fun grantUsageAccess()
    fun confirmBackground()

    /** Links the app, or gives it another profile. */
    fun link(app: AppEntry, profileId: String)
    fun unlink(packageName: String)
}

class Automation(val state: AutomationUi, val actions: AutomationActions)
