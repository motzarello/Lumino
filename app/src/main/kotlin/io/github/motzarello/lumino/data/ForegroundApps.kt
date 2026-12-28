package io.github.motzarello.lumino.data

import android.Manifest
import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageEventsQuery
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Process
import kotlin.time.Duration.Companion.hours

/** Reads which apps come to the front, from the usage events of the system. Nothing is kept. */
class ForegroundApps(private val context: Context) {
    // The first call looks far back: the app in front may have been opened long before Lumino started.
    private var last = System.currentTimeMillis() - 12.hours.inWholeMilliseconds

    /** Granted by the user in the settings, or with "pm grant". */
    val allowed: Boolean
        get() {
            val mode = context.getSystemService(AppOpsManager::class.java)
                .checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
            return mode == AppOpsManager.MODE_ALLOWED || mode == AppOpsManager.MODE_DEFAULT &&
                context.checkSelfPermission(Manifest.permission.PACKAGE_USAGE_STATS) == PackageManager.PERMISSION_GRANTED
        }

    /** Packages that came to the front since the last call, in order. */
    fun opened(): List<String> {
        val now = System.currentTimeMillis()
        // The clock was moved back.
        if (last > now) last = now
        val query = UsageEventsQuery.Builder(last + 1, now + 2)
            .setEventTypes(UsageEvents.Event.ACTIVITY_RESUMED)
            .build()
        val events = context.getSystemService(UsageStatsManager::class.java).queryEvents(query) ?: return emptyList()
        val event = UsageEvents.Event()
        return buildList {
            while (events.getNextEvent(event)) {
                last = maxOf(last, event.timeStamp)
                // The events of an app that was uninstalled since then stay, without its name.
                val app: String? = event.packageName
                if (!app.isNullOrEmpty()) add(app)
            }
        }
    }
}
