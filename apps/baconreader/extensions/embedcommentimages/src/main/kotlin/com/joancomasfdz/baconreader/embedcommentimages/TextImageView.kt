// SPDX-FileCopyrightText: 2026 JoanComasFdz
// SPDX-License-Identifier: GPL-3.0-only

package com.joancomasfdz.baconreader.embedcommentimages

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Matrix
import android.graphics.drawable.Drawable
import android.widget.ImageView

/**
 * An image in a text, drawn from its top left corner. Collapsed, it is scaled to fit the view.
 * Expanded, it fills the view's width: an image taller than the view is cut at its bottom instead
 * of shrunk to the view's height, which leaves a tall screenshot too narrow to read.
 */
@SuppressLint("AppCompatCustomView")
internal class TextImageView(context: Context) : ImageView(context) {
    private val drawMatrix = Matrix()

    /** Whether the image fills the view's width, rather than fitting the view. */
    var fillsWidth = false
        set(value) {
            if (field == value) return
            field = value
            updateMatrix()
        }

    init {
        // The view's size follows the image's. Setting it sets the scale type to FIT_CENTER, so it
        // goes first.
        adjustViewBounds = true
        scaleType = ScaleType.MATRIX
    }

    override fun setFrame(left: Int, top: Int, right: Int, bottom: Int): Boolean {
        val changed = super.setFrame(left, top, right, bottom)
        updateMatrix()
        return changed
    }

    override fun setImageDrawable(drawable: Drawable?) {
        super.setImageDrawable(drawable)
        updateMatrix()
    }

    private fun updateMatrix() {
        val image = drawable ?: return
        val imageWidth = image.intrinsicWidth
        val imageHeight = image.intrinsicHeight
        val viewWidth = width - paddingLeft - paddingRight
        val viewHeight = height - paddingTop - paddingBottom
        if (imageWidth <= 0 || imageHeight <= 0 || viewWidth <= 0 || viewHeight <= 0) return
        val widthScale = viewWidth.toFloat() / imageWidth
        val scale =
            if (fillsWidth) widthScale else Math.min(widthScale, viewHeight.toFloat() / imageHeight)
        drawMatrix.setScale(scale, scale)
        imageMatrix = drawMatrix
    }
}
