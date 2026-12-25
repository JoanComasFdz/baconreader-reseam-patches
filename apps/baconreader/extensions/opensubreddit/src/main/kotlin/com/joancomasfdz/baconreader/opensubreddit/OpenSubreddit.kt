// SPDX-FileCopyrightText: 2026 JoanComasFdz
// SPDX-License-Identifier: GPL-3.0-only

@file:JvmName("OpenSubreddit")

package com.joancomasfdz.baconreader.opensubreddit

import android.content.Context
import android.content.Intent
import android.util.TypedValue
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import app.reseam.runtime.Export
import com.joancomasfdz.baconreader.common.ErrorDialog
import com.joancomasfdz.baconreader.settings.BaconReaderStrings
import com.onelouder.baconreader.reddit.Subreddit

private const val TAG = "OpenSubreddit"
private const val BUTTON_TAG = "baconreader_patches_open_subreddit"
private const val MAIN_ACTIVITY = "com.onelouder.baconreader.ui.main.MainActivity"
private const val EXTRA_REDDIT_ID = "redditId"

/**
 * Called when the sidebar screen shows a subreddit, again for each one searched in it: Open
 * subreddit, over Subscribe and Message Mods.
 */
@Export
fun addOpenButton(subscribe: View?, subreddit: Subreddit?) {
    try {
        if (subscribe !is Button) return
        val name = subreddit?.display_name ?: return
        val row = subscribe.parent as? ViewGroup ?: return
        val card = row.parent as? ViewGroup ?: return
        val button =
            card.findViewWithTag<View>(BUTTON_TAG)
                ?: openButton(subscribe).also { card.addOver(row, it) }
        button.setOnClickListener { view -> openPosts(view.context, name) }
    } catch (exception: Exception) {
        ErrorDialog.report(TAG, "Could not add Open subreddit to the sidebar", exception)
    }
}

/** The sidebar stays open under the posts, so Back returns to it, to subscribe or search again. */
private fun openPosts(context: Context, name: String) {
    context.startActivity(
        Intent().setClassName(context, MAIN_ACTIVITY).putExtra(EXTRA_REDDIT_ID, name)
    )
}

/** Puts the button where the row was, with the row right under it. */
private fun ViewGroup.addOver(row: View, button: View) {
    val rowParams = row.layoutParams as ViewGroup.MarginLayoutParams
    val params =
        LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT,
        )
    params.topMargin = rowParams.topMargin
    // The gap between Subscribe and Message Mods.
    rowParams.topMargin =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 3f, resources.displayMetrics).toInt()
    row.layoutParams = rowParams
    addView(button, indexOfChild(row), params)
}

/** A button that looks like Subscribe. */
private fun openButton(subscribe: Button): Button {
    val context = subscribe.context
    val style = context.resources.getIdentifier("accentButton", "style", context.packageName)
    val button = Button(context, null, 0, style)
    button.tag = BUTTON_TAG
    button.text = BaconReaderStrings.openSubreddit
    button.typeface = subscribe.typeface
    button.setTextSize(TypedValue.COMPLEX_UNIT_PX, subscribe.textSize)
    button.minHeight = subscribe.minHeight
    button.minimumHeight = subscribe.minimumHeight
    return button
}
