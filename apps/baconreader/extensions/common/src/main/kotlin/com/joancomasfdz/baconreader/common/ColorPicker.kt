// SPDX-FileCopyrightText: 2026 JoanComasFdz
// SPDX-License-Identifier: GPL-3.0-only

package com.joancomasfdz.baconreader.common

import android.app.AlertDialog
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.ImageView
import kotlin.math.roundToInt

/** The dialog of color circles that Account colors and Clearer quotes pick a color with. */
object ColorPicker {
    private const val SWATCH_DP = 36
    private const val SWATCH_CELL_DP = 56
    private const val COLUMNS = 4

    /** A circle of [color], described to TalkBack and the tests as [name]. */
    class Swatch(val color: Int, val name: String)

    /**
     * Shows [swatches] in rows of four under [title], the [selected] one outlined. A tap on one
     * calls [onPick] with its index and closes the dialog. [negative] is a button under them, such
     * as "No color", and its action.
     */
    fun show(
        context: Context,
        title: String,
        swatches: List<Swatch>,
        selected: Int?,
        negative: Pair<String, () -> Unit>?,
        onPick: (Int) -> Unit,
    ) {
        val density = context.resources.displayMetrics.density
        val grid = GridLayout(context)
        grid.columnCount = COLUMNS
        val padding = dp(16, density)
        grid.setPadding(padding, padding, padding, 0)
        var dialog: AlertDialog? = null
        swatches.forEachIndexed { index, swatch ->
            val view = ImageView(context)
            view.scaleType = ImageView.ScaleType.CENTER
            view.setImageDrawable(circle(view, swatch.color, SWATCH_DP, index == selected))
            view.contentDescription = swatch.name
            view.setOnClickListener {
                onPick(index)
                dialog?.dismiss()
            }
            grid.addView(
                view,
                ViewGroup.LayoutParams(dp(SWATCH_CELL_DP, density), dp(SWATCH_CELL_DP, density)),
            )
        }
        val builder = AlertDialog.Builder(context).setTitle(title).setView(centered(grid))
        if (negative != null)
            builder.setNegativeButton(negative.first) { _, _ -> negative.second() }
        dialog = builder.show()
    }

    /**
     * A filled circle of [color], outlined when [selected]; an outlined one in the theme's
     * secondary color without a color.
     */
    fun circle(view: View, color: Int?, sizeDp: Int, selected: Boolean): GradientDrawable {
        val density = view.resources.displayMetrics.density
        val circle = GradientDrawable()
        circle.shape = GradientDrawable.OVAL
        val size = dp(sizeDp, density)
        circle.setSize(size, size)
        if (color == null) {
            circle.setColor(Color.TRANSPARENT)
            circle.setStroke(dp(2, density), secondaryColor(view))
        } else {
            circle.setColor(color)
            if (selected) circle.setStroke(dp(3, density), secondaryColor(view))
        }
        return circle
    }

    /** The swatches in the middle of the dialog, which is wider than them. */
    private fun centered(grid: GridLayout): View {
        val frame = FrameLayout(grid.context)
        frame.addView(
            grid,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER_HORIZONTAL,
            ),
        )
        return frame
    }

    /** The color of the app's secondary icons and text in the current theme. */
    private fun secondaryColor(view: View): Int {
        val array =
            view.context.obtainStyledAttributes(intArrayOf(android.R.attr.textColorSecondary))
        try {
            return array.getColor(0, 0xFF888888.toInt())
        } finally {
            array.recycle()
        }
    }

    private fun dp(value: Int, density: Float) = (value * density).roundToInt()
}
