package io.github.motzarello.lumino.automation

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.IBinder
import android.os.PowerManager
import android.util.Log
import io.github.motzarello.lumino.LuminoApplication
import io.github.motzarello.lumino.R
import io.github.motzarello.lumino.data.ForegroundApps
import io.github.motzarello.lumino.led.LedStatus
import io.github.motzarello.lumino.profiles.Lights
import io.github.motzarello.lumino.profiles.ProfileBook
import io.github.motzarello.lumino.ui.MainActivity
import java.io.IOException
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Gives each app its lights while the screen is on. It stops by itself when automation is turned off. */
class AutomationService : Service() {
    private val manager by lazy { (application as LuminoApplication).profileManager }
    private val record by lazy { AutomationRecord(this) }
    private val apps by lazy { ForegroundApps(this) }
    private val scope = MainScope()
    private val front = MutableStateFlow<String?>(null)
    private val follower by lazy {
        AppFollower(packageName, apps::opened) { app -> manager.switchTo(app).also { front.value = app } }
    }
    private var following: Job? = null

    private val screen = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = follow(intent.action == Intent.ACTION_SCREEN_ON)
    }

    override fun onCreate() {
        super.onCreate()
        isRunning = true
        record.started()
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL, getString(R.string.auto_channel), NotificationManager.IMPORTANCE_LOW),
        )
        startForeground(NOTIFICATION, notification(null), ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        registerReceiver(
            screen,
            IntentFilter(Intent.ACTION_SCREEN_ON).apply { addAction(Intent.ACTION_SCREEN_OFF) },
            RECEIVER_NOT_EXPORTED,
        )
        scope.launch {
            combine(manager.book, manager.lights, front) { book, lights, app ->
                if (book.needsService) describe(book, lights, app) else null
            }
                // The profiles cannot be read: the app says why.
                .catch { if (it is IOException) emit(null) else throw it }
                .distinctUntilChanged()
                .collect {
                    if (it == null) stopSelf() else getSystemService(NotificationManager::class.java).notify(NOTIFICATION, notification(it))
                }
        }
        follow(getSystemService(PowerManager::class.java).isInteractive)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_TURN_OFF) {
            scope.launch {
                try {
                    manager.setAutomation(false)
                } catch (_: IOException) {
                    stopSelf()
                }
            }
        }
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        scope.cancel()
        unregisterReceiver(screen)
        record.stopped()
        isRunning = false
        super.onDestroy()
    }

    private fun follow(screenOn: Boolean) {
        following?.cancel()
        if (!screenOn) return
        following = scope.launch(Dispatchers.Default) {
            while (true) {
                follower.check()
                delay(interval)
            }
        }
    }

    private fun describe(book: ProfileBook, lights: Lights, app: String?): String {
        if (lights.status == LedStatus.REPLACED) return getString(R.string.ui_auto_status_paused)
        val profile = book.active?.name ?: getString(R.string.ui_auto_original)
        val name = app?.takeIf { it in book.links }?.let(::appName) ?: return profile
        return "$name · $profile"
    }

    private fun appName(app: String): String? = try {
        packageManager.getApplicationInfo(app, 0).loadLabel(packageManager).toString()
    } catch (_: PackageManager.NameNotFoundException) {
        null
    }

    private fun notification(text: String?): Notification {
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val turnOff = PendingIntent.getService(
            this, 0, Intent(this, AutomationService::class.java).setAction(ACTION_TURN_OFF), PendingIntent.FLAG_IMMUTABLE,
        )
        return Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_tile)
            .setContentTitle(getString(R.string.ui_automation_title))
            .setContentText(text)
            .setContentIntent(open)
            .setOngoing(true)
            .setShowWhen(false)
            .addAction(Notification.Action.Builder(null, getString(R.string.auto_turn_off), turnOff).build())
            .build()
    }

    companion object {
        private const val CHANNEL = "automation"
        private const val NOTIFICATION = 1
        private const val ACTION_TURN_OFF = "io.github.motzarello.lumino.TURN_OFF"
        private val interval = 2.seconds

        /** In this process, the only one where it can be. */
        @Volatile
        var isRunning = false
            private set

        private val ProfileBook.needsService get() = automationOn && links.isNotEmpty()

        /** Starts it if there is something to follow. When the system refuses, the next opening of Lumino tries again. */
        suspend fun startIfNeeded(context: Context) {
            if (isRunning) return
            val needed = try {
                (context.applicationContext as LuminoApplication).profileManager.book.first().needsService
            } catch (_: IOException) {
                false
            }
            if (!needed || !ForegroundApps(context).allowed) return
            try {
                context.startForegroundService(Intent(context, AutomationService::class.java))
            } catch (error: IllegalStateException) {
                Log.i("Lumino", "The system did not let automation start", error)
            }
        }
    }
}
