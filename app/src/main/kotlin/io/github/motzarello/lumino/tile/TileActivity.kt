package io.github.motzarello.lumino.tile

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.SheetValue
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.motzarello.lumino.R
import io.github.motzarello.lumino.ui.LuminoActions
import io.github.motzarello.lumino.ui.LuminoUiState
import io.github.motzarello.lumino.ui.MainViewModel
import io.github.motzarello.lumino.ui.automation.AutomationUi
import io.github.motzarello.lumino.ui.common.AutoAwesome
import io.github.motzarello.lumino.ui.common.CheckSwitch
import io.github.motzarello.lumino.ui.common.Messages
import io.github.motzarello.lumino.ui.common.Restore
import io.github.motzarello.lumino.ui.common.RowIcon
import io.github.motzarello.lumino.ui.common.RowTitle
import io.github.motzarello.lumino.ui.common.ScreenMargin
import io.github.motzarello.lumino.ui.common.rowShapes
import io.github.motzarello.lumino.ui.common.withTap
import io.github.motzarello.lumino.ui.profiles.NoticeCard
import io.github.motzarello.lumino.ui.profiles.ProfileRow
import io.github.motzarello.lumino.ui.theme.LuminoTheme
import io.github.motzarello.lumino.ui.theme.cardColor

/** The list opened by the tile, above whatever is on the screen. */
class TileActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()

    /** The choice is for the app below, if it has a profile of its own. */
    private val actions by lazy {
        object : LuminoActions by viewModel {
            override fun apply(id: String) = viewModel.applyHere(id)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            LuminoTheme {
                if (!viewModel.state.loading) TileSheet(viewModel.state, viewModel.automation, actions, viewModel::setOn, viewModel.messages, ::finish)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refresh()
    }
}

/** What was tapped. The sheet closes when the lights show it, and stays open to say why if they do not. */
private data class Choice(val id: String?)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TileSheet(
    state: LuminoUiState,
    automation: AutomationUi,
    actions: LuminoActions,
    onAutomation: (Boolean) -> Unit,
    messages: SnackbarHostState,
    onClose: () -> Unit,
) {
    val sheet = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded))
    var choice by remember { mutableStateOf<Choice?>(null) }
    val done = choice?.let { it.id == state.activeId && !state.replaced } ?: false
    LaunchedEffect(done) {
        if (done) {
            sheet.hide()
            onClose()
        }
    }
    ModalBottomSheet(onClose, sheetState = sheet) {
        Box(contentAlignment = Alignment.BottomCenter) {
            LazyColumn(
                contentPadding = PaddingValues(start = ScreenMargin, end = ScreenMargin, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
            ) {
                item {
                    Text(
                        stringResource(R.string.ui_nav_profiles),
                        Modifier.padding(start = 8.dp, bottom = 16.dp),
                        style = MaterialTheme.typography.titleLarge,
                    )
                }
                val notice = state.notice ?: when {
                    state.lightPlayOff && state.replaced -> R.string.ui_light_play_off_title
                    state.replaced -> R.string.ui_replaced_title
                    else -> null
                }
                notice?.let {
                    item { NoticeCard(Modifier) { Text(stringResource(it), style = MaterialTheme.typography.bodyMedium) } }
                }
                if (state.profiles.isEmpty()) item { Text(stringResource(R.string.ui_no_profiles), Modifier.padding(8.dp)) }
                itemsIndexed(state.profiles, key = { _, profile -> profile.id }) { index, profile ->
                    val active = profile.id == state.activeId && !state.replaced
                    ProfileRow(
                        profile = profile,
                        selected = active,
                        active = active,
                        shapes = rowShapes(index, state.profiles.size),
                        onClick = {
                            choice = Choice(profile.id)
                            if (!active) actions.apply(profile.id)
                        },
                        modifier = Modifier,
                    )
                }
                if (automation.on || automation.ready && automation.links.isNotEmpty()) {
                    item(key = "automation") {
                        SegmentedListItem(
                            checked = automation.on,
                            onCheckedChange = onAutomation,
                            shapes = rowShapes(0, 1),
                            modifier = Modifier.padding(top = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            colors = ListItemDefaults.segmentedColors(containerColor = cardColor),
                            leadingContent = { RowIcon(Icons.Rounded.AutoAwesome) },
                            trailingContent = { CheckSwitch(automation.on) },
                            supportingContent = {
                                val status = when {
                                    !automation.on -> R.string.ui_auto_status_off
                                    state.replaced -> R.string.ui_auto_status_paused
                                    state.activeId != automation.mainId -> R.string.ui_auto_status_app
                                    else -> R.string.ui_auto_status_on
                                }
                                Text(stringResource(status), Modifier.padding(top = 2.dp))
                            },
                        ) { RowTitle(stringResource(R.string.ui_automation_title)) }
                    }
                }
                if (state.activeId != null) {
                    item {
                        SegmentedListItem(
                            onClick = withTap {
                                choice = Choice(null)
                                actions.restore()
                            },
                            shapes = rowShapes(0, 1),
                            modifier = Modifier.padding(top = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            colors = ListItemDefaults.segmentedColors(containerColor = cardColor),
                            leadingContent = { RowIcon(Icons.Rounded.Restore) },
                        ) { RowTitle(stringResource(R.string.ui_settings_restore)) }
                    }
                }
            }
            Messages(messages, Modifier.padding(bottom = 24.dp))
        }
    }
}
