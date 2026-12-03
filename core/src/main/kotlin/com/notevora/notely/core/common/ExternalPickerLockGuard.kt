package com.notevora.notely.core.common

import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong

/**
 * Prevents App Lock (Immediate mode) from locking the vault mid-operation when the user
 * launches an in-app system document/file picker (SAF CreateDocument / OpenDocument).
 *
 * Screen-off broadcasts still lock immediately, and abandoned pickers exceeding the grace window
 * still lock when the app returns to foreground.
 */
object ExternalPickerLockGuard {
    private const val PICKER_GRACE_WINDOW_MS = 180_000L
    private val suppressUntilMonotonicMs = AtomicLong(0L)

    private fun monotonicNowMs(): Long = TimeUnit.NANOSECONDS.toMillis(System.nanoTime())

    fun markLaunchingPicker() {
        suppressUntilMonotonicMs.set(monotonicNowMs() + PICKER_GRACE_WINDOW_MS)
    }

    fun shouldSuppressImmediateLock(): Boolean =
        monotonicNowMs() < suppressUntilMonotonicMs.get()

    fun consumePickerReturn(): Boolean {
        val deadline = suppressUntilMonotonicMs.getAndSet(0L)
        return deadline > 0L && monotonicNowMs() <= deadline
    }
}
