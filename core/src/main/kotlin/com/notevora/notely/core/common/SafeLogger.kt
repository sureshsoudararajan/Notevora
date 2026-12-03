package com.notevora.notely.core.common

/**
 * Privacy-safe operational logger abstraction. Never emits note content, passwords,
 * recovery keys, transcripts, or cryptographic key material.
 */
object SafeLogger {
    @Volatile
    var isDebugEnabled: Boolean = false

    fun info(tag: String, event: String) {
        if (isDebugEnabled) {
            println("[$tag] INFO: $event")
        }
    }

    fun warn(tag: String, event: String) {
        if (isDebugEnabled) {
            println("[$tag] WARN: $event")
        }
    }

    fun error(tag: String, event: String, errorType: String? = null) {
        if (isDebugEnabled) {
            val suffix = errorType?.let { " ($it)" } ?: ""
            println("[$tag] ERROR: $event$suffix")
        }
    }
}
