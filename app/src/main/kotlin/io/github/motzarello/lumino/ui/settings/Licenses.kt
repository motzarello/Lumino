package io.github.motzarello.lumino.ui.settings

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.motzarello.lumino.R
import io.github.motzarello.lumino.ui.common.AppSheet
import io.github.motzarello.lumino.ui.common.RowTitle
import io.github.motzarello.lumino.ui.common.ScreenMargin
import io.github.motzarello.lumino.ui.common.rowShapes
import io.github.motzarello.lumino.ui.common.withTap
import io.github.motzarello.lumino.ui.theme.cardColor
import io.github.motzarello.lumino.ui.theme.slideAndFade

/** Names are the same in every language. [file] is in the `licenses` folder of the assets. */
private enum class License(val work: String, val license: String, val file: String) {
    LUMINO("Lumino", "GNU General Public License 3.0", "gpl_3.txt"),
    LIBRARIES("Android Jetpack, Kotlin, Material Icons, Okio, JSpecify", "Apache License 2.0", "apache_2.txt"),
    SHIZUKU("Shizuku API", "MIT License", "mit_shizuku.txt"),
    FONT("Google Sans Flex", "SIL Open Font License 1.1", "google_sans_flex.txt"),
}

/** The licenses of Lumino and of what it contains: a tap opens the text. */
@Composable
internal fun LicensesSheet(onDismiss: () -> Unit) {
    var open by rememberSaveable { mutableStateOf<License?>(null) }
    AppSheet(onDismiss) {
        // Back to the list with the gesture of the system: a sheet has no Back button.
        BackHandler(enabled = open != null) { open = null }
        AnimatedContent(
            open,
            Modifier.fillMaxHeight(),
            transitionSpec = { slideAndFade(forward = targetState != null) using null },
            label = "license",
        ) { shown ->
            Column(Modifier.padding(horizontal = ScreenMargin)) {
                Text(
                    shown?.license ?: stringResource(R.string.ui_settings_licenses),
                    Modifier.padding(start = 8.dp, bottom = 16.dp).semantics { heading() },
                    style = MaterialTheme.typography.headlineSmall,
                )
                if (shown == null) LicenseList { open = it } else LicenseText(shown)
            }
        }
    }
}

@Composable
private fun LicenseList(onOpen: (License) -> Unit) = LazyColumn(
    contentPadding = PaddingValues(bottom = 24.dp),
    verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
) {
    items(License.entries) {
        SegmentedListItem(
            onClick = withTap { onOpen(it) },
            shapes = rowShapes(it.ordinal, License.entries.size),
            verticalAlignment = Alignment.CenterVertically,
            colors = ListItemDefaults.segmentedColors(containerColor = cardColor),
            supportingContent = { Text(it.license, Modifier.padding(top = 2.dp)) },
        ) { RowTitle(it.work) }
    }
}

@Composable
private fun LicenseText(license: License) {
    val context = LocalContext.current
    val paragraphs = remember(license) { context.paragraphs(license) }
    LazyColumn(
        Modifier.padding(horizontal = 8.dp),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(paragraphs) { Text(it, style = MaterialTheme.typography.bodyMedium) }
    }
}

/** The files break the lines at 80 characters, which would leave them uneven on the screen. */
private fun Context.paragraphs(license: License): List<String> = assets.open("licenses/${license.file}")
    .bufferedReader()
    .use { it.readText() }
    .split(Regex("""\n\s*\n"""))
    .map { paragraph -> paragraph.lines().joinToString(" ") { it.trim() }.trim() }
    .filter { it.isNotEmpty() }
