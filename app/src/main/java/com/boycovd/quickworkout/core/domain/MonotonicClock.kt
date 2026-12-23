package com.boycovd.quickworkout.core.domain

import android.os.SystemClock

/** Monotonic milliseconds for countdown deadlines (safe across wall-clock changes). */
interface MonotonicClock {
    fun now(): Long
}

class AndroidMonotonicClock : MonotonicClock {
    override fun now(): Long = SystemClock.elapsedRealtime()
}
