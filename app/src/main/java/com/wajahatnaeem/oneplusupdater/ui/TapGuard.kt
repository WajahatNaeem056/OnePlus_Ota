package com.wajahatnaeem.oneplusupdater.ui

import android.os.SystemClock

/**
 * Stops accidental taps from opening things right after a page swipe or a list scroll.
 * Whoever sees swipe-like activity calls [block]; tappable rows check [allowed] before acting.
 */
object TapGuard {
    @Volatile private var blockedUntil = 0L

    fun block(ms: Long) {
        val until = SystemClock.uptimeMillis() + ms
        if (until > blockedUntil) blockedUntil = until
    }

    fun allowed(): Boolean = SystemClock.uptimeMillis() >= blockedUntil
}
