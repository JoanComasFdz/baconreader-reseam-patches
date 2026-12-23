// SPDX-FileCopyrightText: 2026 JoanComasFdz
// SPDX-License-Identifier: GPL-3.0-only

@file:JvmName("ChristmasTheme")

package com.joancomasfdz.baconreader.christmas

import android.animation.ValueAnimator
import android.app.Activity
import android.app.Application
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.provider.Settings
import android.view.View
import android.view.ViewGroup
import android.view.animation.LinearInterpolator
import android.widget.TextView
import app.reseam.runtime.Export
import com.joancomasfdz.baconreader.common.ErrorDialog
import com.joancomasfdz.baconreader.settings.ChristmasThemeSettings
import java.util.Calendar
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

private const val TAG = "ChristmasTheme"

private const val OFF = "0"
private const val ALL_YEAR = "2"

private const val FIRST_SLEIGH_MS = 10_000L
private const val SLEIGH_EVERY_MS = 120_000L
private const val SLEIGH_CROSSING_MS = 9_000L
private const val SNOW_FRAME_MS = 33L

private var toolbarId = 0
private var titleId = 0
private var hatId = 0
private var sleighId = 0

/** When the next sleigh leaves, on SystemClock.elapsedRealtime: the screens share one sleigh. */
private var nextSleighAt = 0L

private val decorations = HashMap<Activity, Decoration>()

/**
 * Called once the app starts, with the ids of the toolbars, of their titles, and of the drawings
 * the patch adds: decorates each screen that has a toolbar while it is in front.
 */
@Export
fun init(application: Application?, toolbar: Int, title: Int, hat: Int, sleigh: Int) {
    if (application == null) return
    toolbarId = toolbar
    titleId = title
    hatId = hat
    sleighId = sleigh
    nextSleighAt = SystemClock.elapsedRealtime() + FIRST_SLEIGH_MS
    application.registerActivityLifecycleCallbacks(
        object : Application.ActivityLifecycleCallbacks {
            override fun onActivityResumed(activity: Activity) = decorate(activity)

            override fun onActivityPaused(activity: Activity) {
                decorations[activity]?.stop()
            }

            override fun onActivityDestroyed(activity: Activity) {
                decorations.remove(activity)
            }

            override fun onActivityCreated(activity: Activity, state: Bundle?) {}

            override fun onActivityStarted(activity: Activity) {}

            override fun onActivityStopped(activity: Activity) {}

            override fun onActivitySaveInstanceState(activity: Activity, state: Bundle) {}
        }
    )
}

private fun decorate(activity: Activity) {
    try {
        val decoration =
            decorations[activity]
                ?: createDecoration(activity)?.also { decorations[activity] = it }
                ?: return
        decoration.update(isChristmas(), animationsEnabled(activity))
    } catch (t: Throwable) {
        ErrorDialog.report(TAG, "Could not show the Christmas theme", t)
    }
}

private fun createDecoration(activity: Activity): Decoration? {
    val toolbar = activity.findViewById<View>(toolbarId) as? ViewGroup ?: return null
    val content = activity.findViewById<View>(android.R.id.content) as? ViewGroup ?: return null
    val hat = activity.getDrawable(hatId) ?: return null
    val sleigh = activity.getDrawable(sleighId) ?: return null
    // The patches' settings show in a window over the app's settings, which stay resumed behind it.
    toolbar.viewTreeObserver.addOnWindowFocusChangeListener { focused ->
        if (focused) decorate(activity)
    }
    return Decoration(toolbar, toolbar.findViewById(titleId), content, hat, sleigh)
}

private fun isChristmas(): Boolean =
    when (ChristmasThemeSettings.christmasTheme.value) {
        OFF -> false
        ALL_YEAR -> true
        else -> {
            val today = Calendar.getInstance()
            val day = today.get(Calendar.DAY_OF_MONTH)
            when (today.get(Calendar.MONTH)) {
                Calendar.DECEMBER -> true
                Calendar.JANUARY -> day <= 6
                else -> false
            }
        }
    }

/** False when "Remove animations" is on, or the battery saver on Android 8 and later. */
private fun animationsEnabled(context: Context): Boolean =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        ValueAnimator.areAnimatorsEnabled()
    } else {
        Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f,
        ) != 0f
    }

/**
 * What one screen shows. All of it is drawn in the views' overlays: it takes no taps, moves
 * nothing, and screen readers don't see it.
 */
private class Decoration(
    private val toolbar: ViewGroup,
    title: TextView?,
    private val content: ViewGroup,
    hat: Drawable,
    private val sleigh: Drawable,
) {
    private val density = toolbar.resources.displayMetrics.density
    private val snow = ToolbarDrawable(toolbar, title, hat, density)
    private var crossing: ValueAnimator? = null
    private var shown = false
    private var moving = false

    private val snowTick =
        object : Runnable {
            override fun run() {
                snow.invalidateSelf()
                toolbar.postDelayed(this, SNOW_FRAME_MS)
            }
        }

    private val sleighTick =
        object : Runnable {
            override fun run() {
                cross()
                nextSleighAt = SystemClock.elapsedRealtime() + SLEIGH_EVERY_MS
                content.postDelayed(this, SLEIGH_EVERY_MS)
            }
        }

    fun update(show: Boolean, animated: Boolean) {
        if (show != shown) {
            shown = show
            if (show) {
                toolbar.overlay.add(snow)
                // The title moves without the toolbar drawing again, as when a search replaces it.
                toolbar.addOnLayoutChangeListener(snow)
                snow.place()
            } else {
                toolbar.overlay.remove(snow)
                toolbar.removeOnLayoutChangeListener(snow)
            }
        }
        snow.snowing = animated
        snow.invalidateSelf()
        if (show && animated) move() else stop()
    }

    private fun move() {
        if (moving) return
        moving = true
        toolbar.post(snowTick)
        content.postDelayed(sleighTick, max(0L, nextSleighAt - SystemClock.elapsedRealtime()))
    }

    fun stop() {
        moving = false
        toolbar.removeCallbacks(snowTick)
        content.removeCallbacks(sleighTick)
        crossing?.cancel()
        crossing = null
        content.overlay.remove(sleigh)
    }

    private fun cross() {
        val width = sleigh.intrinsicWidth
        val height = sleigh.intrinsicHeight
        crossing?.cancel()
        content.overlay.remove(sleigh)
        sleigh.setBounds(-width, 0, 0, height)
        content.overlay.add(sleigh)
        crossing =
            ValueAnimator.ofFloat(0f, 1f).apply {
                duration = SLEIGH_CROSSING_MS
                interpolator = LinearInterpolator()
                addUpdateListener {
                    val done = it.animatedFraction
                    if (done >= 1f) {
                        content.overlay.remove(sleigh)
                        return@addUpdateListener
                    }
                    val left = (done * (content.width + width)).roundToInt() - width
                    val hop = sin(done * 12 * PI) * 3 * density
                    val top = (content.height - height - 10 * density + hop).roundToInt()
                    sleigh.setBounds(left, top, left + width, top + height)
                }
                start()
            }
    }
}

/** The snow over a toolbar, and the hat on the first letter of its title. */
private class ToolbarDrawable(
    private val toolbar: ViewGroup,
    private val title: TextView?,
    private val hat: Drawable,
    private val density: Float,
) : Drawable(), View.OnLayoutChangeListener {
    var snowing = false

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
    private val titleBounds = Rect()

    fun place() {
        setBounds(0, 0, toolbar.width, toolbar.height)
        invalidateSelf()
    }

    override fun onLayoutChange(
        view: View?,
        left: Int,
        top: Int,
        right: Int,
        bottom: Int,
        oldLeft: Int,
        oldTop: Int,
        oldRight: Int,
        oldBottom: Int,
    ) = place()

    override fun draw(canvas: Canvas) {
        if (snowing) drawSnow(canvas)
        drawHat(canvas)
    }

    // Each flake's place follows from its number and the time, so there is nothing to keep.
    private fun drawSnow(canvas: Canvas) {
        val width = bounds.width()
        val seconds = SystemClock.uptimeMillis() % 3_600_000L / 1000f
        repeat((width / (12 * density)).toInt()) { flake ->
            val size = fraction(flake * 0.379f)
            val radius = (0.8f + 1.3f * size) * density
            val fall = fraction(flake * 0.618f + seconds * (0.10f + 0.12f * size))
            val sway = sin(seconds * 0.9f + flake) * 5 * density
            paint.alpha = (120 + 110 * size).toInt()
            canvas.drawCircle(
                fraction(flake * 0.7549f) * width + sway,
                fall * (bounds.height() + 2 * radius) - radius,
                radius,
                paint,
            )
        }
    }

    private fun drawHat(canvas: Canvas) {
        if (title == null || !title.isShown || title.text.isNullOrEmpty()) return
        titleBounds.set(0, 0, title.width, title.height)
        toolbar.offsetDescendantRectToMyCoords(title, titleBounds)
        val letterLeft = titleBounds.left + title.totalPaddingLeft
        // A capital letter is about 0.7 of the text's size high.
        val letterTop = titleBounds.top + title.baseline - 0.7f * title.textSize
        val width = hat.intrinsicWidth
        val height = hat.intrinsicHeight
        val left = (letterLeft - 12 * density).roundToInt()
        val top = max(0f, letterTop + 1.5f * density - height).roundToInt()
        hat.setBounds(left, top, left + width, top + height)
        val saved = canvas.save()
        canvas.rotate(-18f, left + width / 2f, top + height / 2f)
        hat.draw(canvas)
        canvas.restoreToCount(saved)
    }

    override fun setAlpha(alpha: Int) {}

    override fun setColorFilter(filter: ColorFilter?) {}

    @Deprecated("Deprecated in Java") override fun getOpacity() = PixelFormat.TRANSLUCENT
}

private fun fraction(value: Float) = value - value.toInt()
