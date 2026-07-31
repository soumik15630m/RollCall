package com.rollcall.app.ui.util

import android.os.SystemClock
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType

object SanctuaryHaptics {
    private var lastTicksAt = mutableMapOf<String, Long>()

    /** App-wide haptics switch, driven from the user preference. */
    @Volatile
    var enabled: Boolean = true

    private fun fire(key: String, minimumGapMs: Long = 90L, block: () -> Unit) {
        if (!enabled) return
        val now = SystemClock.elapsedRealtime()
        val last = lastTicksAt[key] ?: 0L
        if (now - last < minimumGapMs) return
        lastTicksAt[key] = now
        block()
    }

    fun success(haptic: HapticFeedback) {
        fire("success", 120L) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    fun cost(haptic: HapticFeedback) {
        fire("cost", 180L) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }

    fun neutral(haptic: HapticFeedback) {
        fire("neutral", 80L) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    fun apex(haptic: HapticFeedback) {
        fire("apex", 220L) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    fun tick(haptic: HapticFeedback) {
        fire("tick", 70L) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    fun heartbeat(haptic: HapticFeedback) {
        fire("heartbeat", 110L) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    fun urgent(haptic: HapticFeedback) {
        fire("urgent", 260L) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }

    fun danger(haptic: HapticFeedback) {
        fire("danger", 400L) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }
}
