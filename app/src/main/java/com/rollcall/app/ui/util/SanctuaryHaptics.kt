package com.rollcall.app.ui.util

import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType

/**
 * Distinct haptic "voices" for the app. On Android 12+ (API 30+ primitives) it plays refined
 * VibrationEffect compositions for a premium feel; otherwise it falls back to Compose's
 * HapticFeedback. Gated globally by [enabled] (user preference) with a per-key debounce.
 */
object SanctuaryHaptics {
    private var lastTicksAt = mutableMapOf<String, Long>()

    @Volatile
    var enabled: Boolean = true

    @Volatile
    private var vibrator: Vibrator? = null

    /** Wire up the system vibrator once (from the Activity/Composition context). */
    fun init(context: Context) {
        vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }

    private fun fire(key: String, minimumGapMs: Long = 90L, block: () -> Unit) {
        if (!enabled) return
        val now = SystemClock.elapsedRealtime()
        val last = lastTicksAt[key] ?: 0L
        if (now - last < minimumGapMs) return
        lastTicksAt[key] = now
        block()
    }

    /** Tries a rich composition; returns false if unsupported so the caller can fall back. */
    private fun composition(vararg primitives: Pair<Int, Float>): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return false
        val v = vibrator ?: return false
        if (!v.hasVibrator()) return false
        val ids = primitives.map { it.first }.toIntArray()
        if (!v.areAllPrimitivesSupported(*ids)) return false
        val composition = VibrationEffect.startComposition()
        primitives.forEach { (id, scale) -> composition.addPrimitive(id, scale) }
        v.vibrate(composition.compose())
        return true
    }

    // Primitive shorthands (all API 30+, guarded above).
    private val CLICK get() = VibrationEffect.Composition.PRIMITIVE_CLICK
    private val TICK get() = VibrationEffect.Composition.PRIMITIVE_TICK
    private val LOW_TICK get() = VibrationEffect.Composition.PRIMITIVE_LOW_TICK
    private val QUICK_RISE get() = VibrationEffect.Composition.PRIMITIVE_QUICK_RISE
    private val QUICK_FALL get() = VibrationEffect.Composition.PRIMITIVE_QUICK_FALL

    fun success(haptic: HapticFeedback) = fire("success", 120L) {
        if (!composition(CLICK to 1f, QUICK_RISE to 0.5f)) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }

    fun cost(haptic: HapticFeedback) = fire("cost", 180L) {
        if (!composition(CLICK to 1f, QUICK_FALL to 0.6f)) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
    }

    fun neutral(haptic: HapticFeedback) = fire("neutral", 80L) {
        if (!composition(LOW_TICK to 0.6f)) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }

    fun apex(haptic: HapticFeedback) = fire("apex", 220L) {
        if (!composition(CLICK to 1f, QUICK_RISE to 0.7f, CLICK to 1f)) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    fun tick(haptic: HapticFeedback) = fire("tick", 70L) {
        if (!composition(TICK to 0.7f)) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }

    fun heartbeat(haptic: HapticFeedback) = fire("heartbeat", 110L) {
        if (!composition(LOW_TICK to 0.5f, LOW_TICK to 0.8f)) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }

    fun urgent(haptic: HapticFeedback) = fire("urgent", 260L) {
        if (!composition(CLICK to 1f)) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
    }

    fun danger(haptic: HapticFeedback) = fire("danger", 400L) {
        if (!composition(CLICK to 1f, QUICK_FALL to 1f)) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
    }
}
