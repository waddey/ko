package com.ef50.ko.ui

import android.animation.TimeInterpolator
import android.content.Context
import android.os.SystemClock
import android.view.Choreographer
import android.view.View
import java.util.WeakHashMap

/**
 * Lightweight wall-clock Choreographer animator that works identically even on
 * handheld OS builds (like GammaOS Lite) where global `animator_duration_scale`
 * is set to `0`. Runs only during active transitions (0 CPU / 0 FPS when idle).
 */
internal object ConsoleAnim {
    interface Handle {
        fun cancel()
    }

    @Volatile
    var speedScale: Float = 1.0f

    private val activeViews = WeakHashMap<View, Handle>()

    fun sync(context: Context) {
        speedScale = ConsoleStore.uiAnimationSpeed(context).scale
    }

    fun run(
        durationMs: Long,
        interpolator: TimeInterpolator = ConsoleTheme.easeOut,
        onUpdate: (Float) -> Unit,
        onEnd: (() -> Unit)? = null,
    ): Handle {
        val scaled = (durationMs * speedScale).toLong()
        if (scaled <= 0L) {
            onUpdate(1f)
            onEnd?.invoke()
            return object : Handle {
                override fun cancel() = Unit
            }
        }
        val choreographer = Choreographer.getInstance()
        val startMs = SystemClock.uptimeMillis()
        var cancelled = false
        lateinit var callback: Choreographer.FrameCallback
        callback = Choreographer.FrameCallback {
            if (cancelled) return@FrameCallback
            val elapsed = SystemClock.uptimeMillis() - startMs
            val raw = (elapsed.toFloat() / scaled.toFloat()).coerceIn(0f, 1f)
            val eased = interpolator.getInterpolation(raw)
            onUpdate(eased)
            if (raw >= 1f) {
                cancelled = true
                onEnd?.invoke()
            } else {
                choreographer.postFrameCallback(callback)
            }
        }
        choreographer.postFrameCallback(callback)
        return object : Handle {
            override fun cancel() {
                if (!cancelled) {
                    cancelled = true
                    choreographer.removeFrameCallback(callback)
                }
            }
        }
    }

    fun cancel(view: View) {
        activeViews.remove(view)?.cancel()
    }

    fun animateView(
        view: View,
        durationMs: Long,
        interpolator: TimeInterpolator = ConsoleTheme.easeOut,
        fromAlpha: Float? = null,
        toAlpha: Float? = null,
        fromTx: Float? = null,
        toTx: Float? = null,
        fromTy: Float? = null,
        toTy: Float? = null,
        fromScale: Float? = null,
        toScale: Float? = null,
        fromElevation: Float? = null,
        toElevation: Float? = null,
        onEnd: (() -> Unit)? = null,
    ): Handle {
        cancel(view)
        val a0 = fromAlpha ?: view.alpha
        val tx0 = fromTx ?: view.translationX
        val ty0 = fromTy ?: view.translationY
        val s0 = fromScale ?: view.scaleX
        val e0 = fromElevation ?: view.elevation
        if (fromAlpha != null) view.alpha = fromAlpha
        if (fromTx != null) view.translationX = fromTx
        if (fromTy != null) view.translationY = fromTy
        if (fromScale != null) {
            view.scaleX = fromScale
            view.scaleY = fromScale
        }
        if (fromElevation != null) view.elevation = fromElevation
        lateinit var handle: Handle
        handle = run(
            durationMs = durationMs,
            interpolator = interpolator,
            onUpdate = { f ->
                if (toAlpha != null) view.alpha = a0 + (toAlpha - a0) * f
                if (toTx != null) view.translationX = tx0 + (toTx - tx0) * f
                if (toTy != null) view.translationY = ty0 + (toTy - ty0) * f
                if (toScale != null) {
                    val s = s0 + (toScale - s0) * f
                    view.scaleX = s
                    view.scaleY = s
                }
                if (toElevation != null) view.elevation = e0 + (toElevation - e0) * f
            },
            onEnd = {
                if (activeViews[view] === handle) activeViews.remove(view)
                onEnd?.invoke()
            },
        )
        if ((durationMs * speedScale).toLong() > 0L) {
            activeViews[view] = handle
        }
        return handle
    }
}
