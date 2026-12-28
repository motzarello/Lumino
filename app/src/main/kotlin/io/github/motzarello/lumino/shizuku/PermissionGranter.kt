package io.github.motzarello.lumino.shizuku

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.IBinder
import android.os.RemoteException
import io.github.motzarello.lumino.BuildConfig
import kotlin.coroutines.resume
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import rikka.shizuku.Shizuku

enum class GrantResult { GRANTED, SHIZUKU_NOT_RUNNING, SHIZUKU_DENIED, FAILED }

/** Uses Shizuku once for each permission. The app does not need it afterwards. */
class PermissionGranter(private val context: Context) {

    val isGranted: Boolean
        get() = context.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) ==
            PackageManager.PERMISSION_GRANTED

    val adbCommand: String
        get() = "adb shell pm grant ${context.packageName} ${Manifest.permission.WRITE_SECURE_SETTINGS}"

    suspend fun grant(): GrantResult = grant(Manifest.permission.WRITE_SECURE_SETTINGS)

    /** To know which app is in front. */
    suspend fun grantUsageAccess(): GrantResult = grant(Manifest.permission.PACKAGE_USAGE_STATS)

    private suspend fun grant(permission: String): GrantResult {
        if (!Shizuku.pingBinder() || Shizuku.isPreV11()) return GrantResult.SHIZUKU_NOT_RUNNING
        return try {
            if (!requestShizukuAccess()) return GrantResult.SHIZUKU_DENIED
            withTimeout(SERVICE_TIMEOUT_MS) { runGrantService(permission) }
            if (context.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED) GrantResult.GRANTED else GrantResult.FAILED
        } catch (_: TimeoutCancellationException) {
            GrantResult.FAILED
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: RemoteException) {
            GrantResult.FAILED
        } catch (_: RuntimeException) {
            // This is how Shizuku reports its errors, for example if it stops during the request.
            if (Shizuku.pingBinder()) GrantResult.FAILED else GrantResult.SHIZUKU_NOT_RUNNING
        }
    }

    private suspend fun requestShizukuAccess(): Boolean {
        if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) return true
        // True when the user chose "Deny and don't ask again".
        if (Shizuku.shouldShowRequestPermissionRationale()) return false
        return suspendCancellableCoroutine { continuation ->
            val listener = object : Shizuku.OnRequestPermissionResultListener {
                override fun onRequestPermissionResult(requestCode: Int, grantResult: Int) {
                    if (requestCode != REQUEST_CODE) return
                    Shizuku.removeRequestPermissionResultListener(this)
                    if (continuation.isActive) {
                        continuation.resume(grantResult == PackageManager.PERMISSION_GRANTED)
                    }
                }
            }
            continuation.invokeOnCancellation { Shizuku.removeRequestPermissionResultListener(listener) }
            Shizuku.addRequestPermissionResultListener(listener)
            Shizuku.requestPermission(REQUEST_CODE)
        }
    }

    private suspend fun runGrantService(permission: String) {
        val args = Shizuku.UserServiceArgs(ComponentName(context.packageName, GrantService::class.java.name))
            .daemon(false)
            .processNameSuffix("grant")
            .debuggable(BuildConfig.DEBUG)
            .version(BuildConfig.VERSION_CODE)
        var connection: ServiceConnection? = null
        try {
            val binder = suspendCancellableCoroutine<IBinder> { continuation ->
                val callback = object : ServiceConnection {
                    override fun onServiceConnected(name: ComponentName, service: IBinder) {
                        if (continuation.isActive) continuation.resume(service)
                    }

                    override fun onServiceDisconnected(name: ComponentName) = Unit
                }
                connection = callback
                Shizuku.bindUserService(args, callback)
            }
            withContext(Dispatchers.IO) {
                IGrantService.Stub.asInterface(binder).grant(context.packageName, permission)
            }
        } finally {
            connection?.let { runCatching { Shizuku.unbindUserService(args, it, true) } }
        }
    }

    private companion object {
        const val REQUEST_CODE = 1
        const val SERVICE_TIMEOUT_MS = 10_000L
    }
}
