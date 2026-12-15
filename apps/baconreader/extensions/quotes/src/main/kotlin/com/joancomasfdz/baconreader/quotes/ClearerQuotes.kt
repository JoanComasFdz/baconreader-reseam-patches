// SPDX-FileCopyrightText: 2026 JoanComasFdz
// SPDX-License-Identifier: GPL-3.0-only

@file:JvmName("ClearerQuotes")

package com.joancomasfdz.baconreader.quotes

import android.content.res.Resources
import android.graphics.Canvas
import android.graphics.Paint
import android.text.Layout
import android.text.SpannableStringBuilder
import android.text.style.QuoteSpan
import android.util.Log
import app.reseam.runtime.Export
import com.joancomasfdz.baconreader.common.ColorPalette
import com.joancomasfdz.baconreader.settings.ClearerQuotesSettings
import com.onelouder.baconreader.utils.ThemeHelper

private const val TAG = "ClearerQuotes"

/** The width of the line, in dp. */
private const val STRIPE_DP = 3f

/** The space between the line and the quote's text, in dp. */
private const val GAP_DP = 8f

/**
 * The theme attributes of user names', upvotes' and downvotes' colors, as the app resolves them.
 */
@Volatile private var userNamesAttribute = 0
@Volatile private var upvotesAttribute = 0
@Volatile private var downvotesAttribute = 0

/** Called when the app starts, with the ids of the theme attributes of the theme's colors. */
@Export
fun init(userNames: Int, upvotes: Int, downvotes: Int) {
    userNamesAttribute = userNames
    upvotesAttribute = upvotes
    downvotesAttribute = downvotes
}

/**
 * The color "Quote line color" picks: one of the theme's, which ThemeHelper holds for the theme in
 * use, or one of [ColorPalette]'s. Null for the text's own color.
 */
private fun lineColor(): Int? {
    val key = ClearerQuotesSettings.quoteLineColor.value
    return when (key) {
        "text" -> null
        "upvotes" -> ThemeHelper.getData(upvotesAttribute)
        "downvotes" -> ThemeHelper.getData(downvotesAttribute)
        else -> ColorPalette.colorOf(key) ?: ThemeHelper.getData(userNamesAttribute)
    }
}

/**
 * Called in place of the app's `setSpan` for a quote: sets a [QuoteBar] instead of Android's
 * default `QuoteSpan`, a 2 px blue line 2 px from the text.
 */
@Export
@Suppress("UNUSED_PARAMETER")
fun setQuote(
    text: SpannableStringBuilder,
    original: Any?,
    start: Int,
    end: Int,
    flags: Int,
) {
    text.setSpan(QuoteBar(), start, end, flags)
}

/**
 * A quote's line, in the color "Quote line color" picks, with a gap before the text. Still a
 * [QuoteSpan], for anything that looks quotes up by their class.
 */
class QuoteBar : QuoteSpan() {
    private val density = Resources.getSystem().displayMetrics.density
    private val stripe = STRIPE_DP * density
    private val gap = GAP_DP * density

    override fun getLeadingMargin(first: Boolean): Int = (stripe + gap).toInt()

    override fun getColor(): Int = color(null)

    private fun color(text: Int?): Int =
        try {
            lineColor() ?: text ?: super.getColor()
        } catch (ex: Exception) {
            Log.i(TAG, "Could not read the quote line's color", ex)
            text ?: super.getColor()
        }

    override fun drawLeadingMargin(
        canvas: Canvas,
        paint: Paint,
        x: Int,
        dir: Int,
        top: Int,
        baseline: Int,
        bottom: Int,
        text: CharSequence,
        start: Int,
        end: Int,
        first: Boolean,
        layout: Layout,
    ) {
        val style = paint.style
        val color = paint.color
        paint.style = Paint.Style.FILL
        paint.color = color(color)
        canvas.drawRect(x.toFloat(), top.toFloat(), x + dir * stripe, bottom.toFloat(), paint)
        paint.style = style
        paint.color = color
    }
}
