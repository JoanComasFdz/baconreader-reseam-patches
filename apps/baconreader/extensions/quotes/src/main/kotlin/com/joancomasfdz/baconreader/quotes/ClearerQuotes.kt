// SPDX-FileCopyrightText: 2026 JoanComasFdz
// SPDX-License-Identifier: GPL-3.0-only

@file:JvmName("ClearerQuotes")

package com.joancomasfdz.baconreader.quotes

import android.app.Activity
import android.content.res.Resources
import android.graphics.Canvas
import android.graphics.Paint
import android.text.Layout
import android.text.SpannableStringBuilder
import android.text.style.QuoteSpan
import android.util.Log
import app.reseam.runtime.Export
import com.joancomasfdz.baconreader.common.ColorPalette
import com.joancomasfdz.baconreader.common.ColorPicker
import com.joancomasfdz.baconreader.common.ErrorDialog
import com.joancomasfdz.baconreader.settings.BaconReaderStrings
import com.joancomasfdz.baconreader.settings.ClearerQuotesSettings
import com.onelouder.baconreader.utils.ThemeHelper

private const val TAG = "ClearerQuotes"

/** The width of the line, in dp. */
private const val STRIPE_DP = 3f

/** The space between the line and the quote's text, in dp. */
private const val GAP_DP = 8f

/**
 * The ids of the theme attributes of user names', upvotes', downvotes' and the text's colors, which
 * the app's ThemeHelper holds for the theme in use.
 */
@Volatile private var userNamesAttribute = 0
@Volatile private var upvotesAttribute = 0
@Volatile private var downvotesAttribute = 0
@Volatile private var textAttribute = 0

/** Called when the app starts, with the ids of the theme attributes of the theme's colors. */
@Export
fun init(userNames: Int, upvotes: Int, downvotes: Int, text: Int) {
    userNamesAttribute = userNames
    upvotesAttribute = upvotes
    downvotesAttribute = downvotes
    textAttribute = text
}

/** A color "Quote line color" offers: [key] is its saved value. */
private class LineColor(val key: String, val name: String, val color: () -> Int)

/** The theme's colors, in the theme in use, then Account colors' palette. */
private val lineColors: List<LineColor>
    get() =
        listOf(
            LineColor("user_names", BaconReaderStrings.quoteLineColorUserNames) {
                ThemeHelper.getData(userNamesAttribute)
            },
            LineColor("upvotes", BaconReaderStrings.quoteLineColorUpvotes) {
                ThemeHelper.getData(upvotesAttribute)
            },
            LineColor("downvotes", BaconReaderStrings.quoteLineColorDownvotes) {
                ThemeHelper.getData(downvotesAttribute)
            },
            LineColor("text", BaconReaderStrings.quoteLineColorText) {
                ThemeHelper.getData(textAttribute)
            },
        ) + ColorPalette.colors.map { entry -> LineColor(entry.key, entry.name) { entry.color } }

/** The color picked, or the default, the theme's user names, for a value no longer offered. */
private fun picked(): LineColor {
    val colors = lineColors
    val key = ClearerQuotesSettings.quoteLineColorChoice.value
    return colors.firstOrNull { it.key == key } ?: colors.first()
}

/** The summary of "Quote line color" in the settings: the name of the color picked. */
@Export fun summary(): String = picked().name

/**
 * Called by a tap on "Quote line color" in the settings: shows its colors as circles, as Account
 * colors does, and saves the one tapped.
 */
@Export
fun pickColor(activity: Activity?) {
    if (activity == null) return
    try {
        val colors = lineColors
        val picked = picked()
        ColorPicker.show(
            activity,
            BaconReaderStrings.quoteLineColor,
            colors.map { ColorPicker.Swatch(it.color(), it.name) },
            colors.indexOfFirst { it.key == picked.key },
            null,
        ) { index ->
            ClearerQuotesSettings.quoteLineColorChoice.value = colors[index].key
        }
    } catch (t: Throwable) {
        ErrorDialog.report(TAG, "Could not show the quote line colors", t)
    }
}

/**
 * The color "Quote line color" picks. Null for the theme's text: the line then takes the color of
 * the quote's own text.
 */
private fun lineColor(): Int? {
    val picked = picked()
    return if (picked.key == "text") null else picked.color()
}

/**
 * Called in place of the app's `setSpan` for a quote: sets a [QuoteBar] instead of Android's
 * default `QuoteSpan`, a 2 px pure blue line 2 px from the text.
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
