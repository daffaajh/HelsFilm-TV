package com.anyfilm.app.data.backend

import android.os.Build

actual fun defaultDeviceName(): String {
    val model = Build.MODEL?.trim().orEmpty()
    return model.ifEmpty { "Android TV" }
}

/** Dedicated TV/STB app always registers as `androidtv` so mobile handoff can target it. */
actual fun devicePlatform(): String = "androidtv"

actual fun deviceSupportsTv(): Boolean = true
