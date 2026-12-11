package dev.blackout.player.core.common

import javax.inject.Inject
import javax.inject.Singleton

fun interface Clock {
    fun nowSec(): Long
}

@Singleton
class SystemClock @Inject constructor() : Clock {
    override fun nowSec(): Long = System.currentTimeMillis() / 1000L
}
