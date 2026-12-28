package io.github.motzarello.lumino.profiles

import io.github.motzarello.lumino.led.ApplyResult
import io.github.motzarello.lumino.led.ConfigException
import io.github.motzarello.lumino.led.ConfigProblem
import io.github.motzarello.lumino.led.LedRepository
import io.github.motzarello.lumino.led.LedScene
import io.github.motzarello.lumino.led.LedState
import io.github.motzarello.lumino.led.LedStatus
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** What is known about the lights. [status] is null when they cannot be read, and [problem] says why. */
data class Lights(
    val on: Boolean = true,
    val status: LedStatus? = null,
    val problem: ConfigProblem? = null,
    /** The lights of the profile are still there, but Light Play is off and does not show them. */
    val lightPlayOff: Boolean = false,
)

/**
 * Keeps the profiles and the lights in step. One per process, and one change at a time.
 *
 * The lights change first: a profile is stored as active, or with its new look, only if the tablet accepted it.
 * Every change fails with an IOException if the profiles cannot be read or written.
 *
 * @param trial works like [leds] but with a backup of its own, which holds what the lights were before a trial. It is
 * on disk: if the app is killed during a trial, the next start puts them back.
 * @param scope outlives the screens, so that a trial ends even if they are closed.
 */
class ProfileManager(
    private val profiles: ProfileRepository,
    private val leds: LedRepository,
    private val trial: LedRepository,
    private val scope: CoroutineScope,
    private val trialTime: Duration = 5.seconds,
) {
    val book: Flow<ProfileBook> = profiles.book

    private val mutableLights = MutableStateFlow(Lights())
    val lights: StateFlow<Lights> = mutableLights.asStateFlow()

    private val mutex = Mutex()
    private var trialEnd: Job? = null

    /** Looks at the lights again. During a trial they are not those of the profile, so nothing changes. */
    suspend fun refresh() = locked {
        if (trialEnd == null) {
            putBackTrial()
            look()
        }
    }

    suspend fun apply(id: String): ApplyResult = change {
        val profile = profiles.book.first().profiles.find { it.id == id } ?: return@change ApplyResult.Success
        leds.apply(profile.look, profile.scenes).also { if (it == ApplyResult.Success) profiles.setActive(id) }
    }

    /** Puts the original lights back. */
    suspend fun restore(): ApplyResult = change {
        leds.restore().also { if (it.leavesNothing) profiles.setActive(null) }
    }

    /** Accepts the lights chosen outside Lumino. */
    suspend fun keepCurrent(): ApplyResult = change {
        leds.keepCurrent().also { if (it.leavesNothing) profiles.setActive(null) }
    }

    /** Applies the active profile again if its lights changed, but never over lights chosen outside Lumino. */
    suspend fun save(profile: Profile): ApplyResult = change {
        val book = profiles.book.first()
        val old = book.active?.takeIf { it.id == profile.id }
        val result = if (old == null || old.look == profile.look && old.scenes == profile.scenes) {
            ApplyResult.Success
        } else {
            when (status()) {
                LedStatus.ACTIVE -> leds.apply(profile.look, profile.scenes)
                LedStatus.REPLACED, LedStatus.NONE -> ApplyResult.Success
            }
        }
        if (result == ApplyResult.Success) profiles.save(profile)
        result
    }

    /** Deleting the active profile puts the original lights back first. */
    suspend fun delete(id: String): ApplyResult = change {
        val result = if (profiles.book.first().activeId == id) leds.restore() else ApplyResult.Success
        if (!result.leavesNothing) return@change result
        profiles.delete(id)
        ApplyResult.Success
    }

    /** Shows [look] for a few seconds in whatever situation the tablet is now, except in a game. */
    suspend fun tryOut(look: LedState): ApplyResult = locked {
        trialEnd?.cancel()
        trialEnd = null
        val result = trial.apply(look, trialScenes)
        if (result == ApplyResult.Success) {
            trialEnd = scope.launch {
                delay(trialTime)
                val finished = coroutineContext[Job]
                // Another trial may have started while this one was waiting for its turn.
                locked { if (trialEnd === finished) finishTrial() }
            }
        } else {
            putBackTrial()
            look()
        }
        result
    }

    suspend fun endTrial() = locked {
        if (trialEnd != null) {
            trialEnd?.cancel()
            finishTrial()
        }
    }

    private fun finishTrial() {
        trialEnd = null
        putBackTrial()
        look()
    }

    /** A change is made on the real lights, not on those of a trial. */
    private suspend fun change(block: suspend () -> ApplyResult): ApplyResult = locked {
        trialEnd?.cancel()
        trialEnd = null
        try {
            putBackTrial()
            block()
        } catch (error: ConfigException) {
            ApplyResult.Incompatible(error.problem)
        } finally {
            look()
        }
    }

    /** @throws ConfigException if the lights cannot be read. */
    private fun status() = leds.inspect().status

    /** If something else changed the lights during the trial, that choice stays. */
    private fun putBackTrial() {
        try {
            when (trial.inspect().status) {
                LedStatus.NONE -> Unit
                LedStatus.ACTIVE -> trial.restore()
                LedStatus.REPLACED -> trial.keepCurrent()
            }
        } catch (_: ConfigException) {
            // The backup of the trial stays for the next time. Looking at the lights reports the problem.
        }
    }

    private fun look() {
        mutableLights.value = try {
            leds.inspect().let { Lights(it.lightsOn, it.status, lightPlayOff = it.lightPlayOff) }
        } catch (error: ConfigException) {
            Lights(problem = error.problem)
        }
    }

    private val ApplyResult.leavesNothing get() = this == ApplyResult.Success || this == ApplyResult.NothingToRestore

    /**
     * In the order of the calls: the turn is taken before moving to another thread. Not interrupted halfway when the
     * screen that asked for it is closed.
     */
    private suspend fun <T> locked(block: suspend () -> T): T = withContext(NonCancellable) {
        mutex.withLock { withContext(scope.coroutineContext.minusKey(Job)) { block() } }
    }

    private companion object {
        /** Games are left out: their switch may have an unknown value, and nobody edits a profile while playing. */
        val trialScenes = setOf(LedScene.SOUND, LedScene.CHARGE, LedScene.COOL)
    }
}
