package io.github.motzarello.lumino.data

import android.os.Build

/** Color codes depend on the model: on other REDMAGIC devices the same number is a different color. */
object DeviceSupport {
    private const val DEVICE_PREFIX = "PQ85P01"

    val isSupported: Boolean get() = Build.DEVICE.startsWith(DEVICE_PREFIX)
}
