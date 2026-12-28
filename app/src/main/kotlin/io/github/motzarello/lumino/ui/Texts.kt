package io.github.motzarello.lumino.ui

import androidx.annotation.StringRes
import io.github.motzarello.lumino.R
import io.github.motzarello.lumino.led.ApplyResult
import io.github.motzarello.lumino.led.ConfigProblem
import io.github.motzarello.lumino.shizuku.GrantResult

/** Null when there is nothing to report. */
@StringRes
fun ApplyResult.errorText(): Int? = when (this) {
    ApplyResult.Success -> null
    ApplyResult.DeviceUnsupported -> R.string.device_unsupported
    ApplyResult.PermissionMissing -> R.string.error_permission
    ApplyResult.WriteFailed -> R.string.error_write
    ApplyResult.NothingToRestore -> R.string.error_no_backup
    is ApplyResult.Incompatible -> problem.text()
}

@StringRes
fun ConfigProblem.text(): Int = when (this) {
    ConfigProblem.MISSING -> R.string.problem_missing
    ConfigProblem.UNSUPPORTED_VERSION -> R.string.problem_version
    ConfigProblem.READ_DENIED -> R.string.problem_read_denied
    ConfigProblem.UNKNOWN_GAME_SWITCH -> R.string.problem_game_switch
    ConfigProblem.BACKUP_UNREADABLE -> R.string.problem_backup
    ConfigProblem.MALFORMED, ConfigProblem.SCENE_NOT_FOUND -> R.string.problem_malformed
}

@StringRes
fun GrantResult.text(): Int = when (this) {
    GrantResult.GRANTED -> R.string.grant_done
    GrantResult.SHIZUKU_NOT_RUNNING -> R.string.grant_not_running
    GrantResult.SHIZUKU_DENIED -> R.string.grant_denied
    GrantResult.FAILED -> R.string.grant_failed
}
