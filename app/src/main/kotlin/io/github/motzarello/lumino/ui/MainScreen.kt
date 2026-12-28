package io.github.motzarello.lumino.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import io.github.motzarello.lumino.R
import io.github.motzarello.lumino.led.ApplyResult
import io.github.motzarello.lumino.led.ConfigProblem
import io.github.motzarello.lumino.led.DemoProfile
import io.github.motzarello.lumino.shizuku.GrantResult

@Composable
fun MainScreen(
    state: UiState,
    onGrant: () -> Unit,
    onApply: (DemoProfile) -> Unit,
    onRestore: () -> Unit,
) {
    Scaffold { insets ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(insets)
                .padding(24.dp)
                .widthIn(max = 560.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.headlineLarge,
                modifier = Modifier.semantics { heading() },
            )

            state.message?.let {
                Text(
                    text = stringResource(it.text()),
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }

            when {
                !state.deviceSupported -> Text(stringResource(R.string.device_unsupported))
                state.problem != null -> Text(stringResource(state.problem.text()))
                !state.permissionGranted -> PermissionCard(state, onGrant)
                else -> Profiles(state, onApply, onRestore)
            }
        }
    }
}

@Composable
private fun PermissionCard(state: UiState, onGrant: () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Title(R.string.permission_title)
            Text(stringResource(R.string.permission_text))
            Button(onClick = onGrant, enabled = !state.busy) {
                Text(stringResource(R.string.permission_grant))
            }
            Text(stringResource(R.string.permission_adb))
            SelectionContainer {
                Text(state.adbCommand, fontFamily = FontFamily.Monospace)
            }
        }
    }
}

@Composable
private fun Profiles(state: UiState, onApply: (DemoProfile) -> Unit, onRestore: () -> Unit) {
    val snapshot = state.snapshot
    if (snapshot != null && !snapshot.lightsOn) {
        Text(stringResource(R.string.lights_off))
    }
    Title(R.string.profiles_title)
    DemoProfile.entries.forEach { profile ->
        Button(
            onClick = { onApply(profile) },
            enabled = state.canChangeLights,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(stringResource(profile.label()))
        }
    }
    Text(stringResource(R.string.profiles_note), style = MaterialTheme.typography.bodyMedium)
    OutlinedButton(
        onClick = onRestore,
        enabled = state.canChangeLights && snapshot?.hasBackup == true,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(stringResource(R.string.restore))
    }
}

@Composable
private fun Title(@StringRes text: Int) {
    Text(
        text = stringResource(text),
        style = MaterialTheme.typography.titleLarge,
        modifier = Modifier.semantics { heading() },
    )
}

@StringRes
private fun DemoProfile.label(): Int = when (this) {
    DemoProfile.RED -> R.string.profile_red
    DemoProfile.BLUE -> R.string.profile_blue
    DemoProfile.OFF -> R.string.profile_off
}

@StringRes
private fun Message.text(): Int = when (this) {
    is Message.Applied -> result.text(success = R.string.applied)
    is Message.Restored -> result.text(success = R.string.restored)
    is Message.Granted -> when (result) {
        GrantResult.GRANTED -> R.string.grant_done
        GrantResult.SHIZUKU_NOT_RUNNING -> R.string.grant_not_running
        GrantResult.SHIZUKU_DENIED -> R.string.grant_denied
        GrantResult.FAILED -> R.string.grant_failed
    }
}

@StringRes
private fun ApplyResult.text(@StringRes success: Int): Int = when (this) {
    ApplyResult.Success -> success
    ApplyResult.DeviceUnsupported -> R.string.device_unsupported
    ApplyResult.PermissionMissing -> R.string.error_permission
    ApplyResult.WriteFailed -> R.string.error_write
    ApplyResult.NothingToRestore -> R.string.error_no_backup
    is ApplyResult.Incompatible -> problem.text()
}

@StringRes
private fun ConfigProblem.text(): Int = when (this) {
    ConfigProblem.MISSING -> R.string.problem_missing
    ConfigProblem.UNSUPPORTED_VERSION -> R.string.problem_version
    ConfigProblem.READ_DENIED -> R.string.problem_read_denied
    ConfigProblem.UNKNOWN_GAME_SWITCH -> R.string.problem_game_switch
    ConfigProblem.BACKUP_UNREADABLE -> R.string.problem_backup
    ConfigProblem.MALFORMED, ConfigProblem.SCENE_NOT_FOUND -> R.string.problem_malformed
}
