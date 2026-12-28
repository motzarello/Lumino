package io.github.motzarello.lumino.ui.automation

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import java.text.Collator

/** Every app with an icon in the launcher, by name, without Lumino. Slow: not on the main thread. */
fun installedApps(context: Context): List<AppEntry> {
    val manager = context.packageManager
    val size = (48 * context.resources.displayMetrics.density).toInt()
    val launchable = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    val names = Collator.getInstance()
    return manager.queryIntentActivities(launchable, 0)
        .map { it.activityInfo }
        .distinctBy { it.packageName }
        .filterNot { it.packageName.startsWith("io.github.motzarello.lumino") }
        .map {
            AppEntry(
                packageName = it.packageName,
                name = it.applicationInfo.loadLabel(manager).toString(),
                icon = it.loadIcon(manager).toBitmap(size, size).asImageBitmap(),
                game = it.applicationInfo.category == ApplicationInfo.CATEGORY_GAME,
            )
        }
        .sortedWith { a, b -> names.compare(a.name, b.name) }
}
