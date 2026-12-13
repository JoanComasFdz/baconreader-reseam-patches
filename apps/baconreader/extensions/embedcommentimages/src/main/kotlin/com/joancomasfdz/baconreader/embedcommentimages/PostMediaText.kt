// SPDX-FileCopyrightText: 2026 JoanComasFdz
// SPDX-License-Identifier: GPL-3.0-only

package com.joancomasfdz.baconreader.embedcommentimages

import android.content.Context
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/**
 * The text of an image, GIF or video post, under its media in the media viewer and in the Slide
 * Show View. The media takes the height the text leaves it, so a text with images would push it off
 * the screen. The text and its images go in a scroll that takes at most a part of the height, and
 * the media keeps the rest.
 */
internal object PostMediaText {
    private const val ID = "baconreader_patches_post_media_text"

    /** The share of the media's column the text and its images take at most. */
    private const val MAX_SHARE = 3

    /**
     * Puts [text] in a capped scroll, in a vertical column where its images go. "Fix slide show"
     * already puts the Slide Show View's text in a scroll: that one is capped.
     */
    fun makeScrollable(text: TextView) {
        val current = text.parent as? ViewGroup ?: return
        if (current.parent is CappedFrame) return
        val scroll =
            if (current.parent is ScrollView && current is LinearLayout)
                current.parent as ScrollView
            else wrapInScroll(text) ?: return
        val parent = scroll.parent as? ViewGroup ?: return
        val index = parent.indexOfChild(scroll)
        val params = scroll.layoutParams
        parent.removeViewAt(index)

        val frame = CappedFrame(text.context)
        frame.id = text.resources.getIdentifier(ID, "id", text.context.packageName)
        frame.addView(
            scroll,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ),
        )
        parent.addView(frame, index, params)
    }

    /** Wraps [text] in a column in a scroll, at its place, and returns the scroll. */
    private fun wrapInScroll(text: TextView): ScrollView? {
        val parent = text.parent as? ViewGroup ?: return null
        val index = parent.indexOfChild(text)
        val params = text.layoutParams
        val margins = params as? ViewGroup.MarginLayoutParams
        parent.removeViewAt(index)

        val context = text.context
        val column = LinearLayout(context)
        column.orientation = LinearLayout.VERTICAL
        column.addView(
            text,
            LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                )
                .apply {
                    if (margins != null) {
                        setMargins(
                            margins.leftMargin,
                            margins.topMargin,
                            margins.rightMargin,
                            margins.bottomMargin,
                        )
                    }
                },
        )
        val scroll = ScrollView(context)
        scroll.addView(
            column,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ),
        )
        val scrollParams =
            if (params is LinearLayout.LayoutParams) {
                LinearLayout.LayoutParams(params.width, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    weight = params.weight
                }
            } else {
                ViewGroup.LayoutParams(params.width, ViewGroup.LayoutParams.WRAP_CONTENT)
            }
        parent.addView(scroll, index, scrollParams)
        return scroll
    }

    /** At most [MAX_SHARE] of the height its parent offers it. */
    private class CappedFrame(context: Context) : FrameLayout(context) {
        override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
            val mode = View.MeasureSpec.getMode(heightMeasureSpec)
            val size = View.MeasureSpec.getSize(heightMeasureSpec)
            val capped =
                if (mode == View.MeasureSpec.UNSPECIFIED || size <= 0) heightMeasureSpec
                else View.MeasureSpec.makeMeasureSpec(size / MAX_SHARE, View.MeasureSpec.AT_MOST)
            super.onMeasure(widthMeasureSpec, capped)
        }
    }
}
