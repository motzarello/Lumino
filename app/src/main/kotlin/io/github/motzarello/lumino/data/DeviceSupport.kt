package io.github.motzarello.lumino.data

import android.os.Build

/** I codici colore dipendono dal modello: su altri RedMagic lo stesso numero è un colore diverso. */
object DeviceSupport {
    private const val DEVICE_PREFIX = "PQ85P01"

    val isSupported: Boolean get() = Build.DEVICE.startsWith(DEVICE_PREFIX)
}
