// SPDX-FileCopyrightText: 2026 JoanComasFdz
// SPDX-License-Identifier: GPL-3.0-only

package com.joancomasfdz.baconreader.wiki

import android.app.Activity
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.webkit.WebView
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.joancomasfdz.baconreader.settings.BaconReaderStrings
import java.lang.ref.WeakReference
import java.util.WeakHashMap

/**
 * A find bar under the toolbar of BaconReader's browser, like Search comments' one, backed by the
 * WebView's own find in page.
 */
internal class WikiFindBar
private constructor(
    private val activity: Activity,
    private val webView: WebView,
    toolbarLayout: ViewGroup,
) {
    private val bar = LinearLayout(activity)
    private val input = EditText(activity)
    private val counter = TextView(activity)
    private val findRunnable = Runnable { find() }
    private var query = ""

    init {
        val secondary =
            ColorStateList.valueOf(
                themeColor(activity, android.R.attr.textColorSecondary, Color.GRAY)
            )

        bar.orientation = LinearLayout.HORIZONTAL
        bar.gravity = Gravity.CENTER_VERTICAL
        bar.setBackgroundColor(appColor(activity, "bgColor", Color.BLACK))
        bar.elevation = dp(activity, 4).toFloat()
        bar.isClickable = true // Touches do not reach the page below.

        input.id = resourceId(activity, "baconreader_patches_wiki_find_field")
        input.background = null
        input.setSingleLine(true)
        input.inputType = InputType.TYPE_CLASS_TEXT
        input.imeOptions = EditorInfo.IME_ACTION_SEARCH
        input.hint = BaconReaderStrings.wikiFind
        input.setHintTextColor(secondary)
        input.setTextColor(
            themeColor(activity, android.R.attr.textColorPrimary, secondary.defaultColor)
        )
        input.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
        input.setPadding(dp(activity, 16), 0, dp(activity, 8), 0)
        input.addTextChangedListener(
            object : TextWatcher {
                override fun beforeTextChanged(
                    s: CharSequence?,
                    start: Int,
                    count: Int,
                    after: Int,
                ) {}

                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}

                override fun afterTextChanged(s: Editable?) {
                    main.removeCallbacks(findRunnable)
                    main.postDelayed(findRunnable, FIND_DELAY_MS)
                }
            }
        )
        input.setOnEditorActionListener { _, _, _ ->
            main.removeCallbacks(findRunnable)
            hideKeyboard()
            if (query != currentQuery()) find() else move(true)
            true
        }
        bar.addView(input, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f))

        counter.id = resourceId(activity, "baconreader_patches_wiki_find_count")
        counter.setTextColor(secondary)
        counter.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
        counter.setPadding(dp(activity, 4), 0, dp(activity, 4), 0)
        bar.addView(
            counter,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ),
        )

        bar.addView(
            iconButton(
                "ic_menu_arrow_up_black_24dp",
                BaconReaderStrings.wikiFindPrevious,
                secondary,
            ) {
                move(false)
            },
            LinearLayout.LayoutParams(dp(activity, 36), ViewGroup.LayoutParams.MATCH_PARENT),
        )
        bar.addView(
            iconButton(
                "ic_menu_arrow_down_black_24dp",
                BaconReaderStrings.wikiFindNext,
                secondary,
            ) {
                move(true)
            },
            LinearLayout.LayoutParams(dp(activity, 36), ViewGroup.LayoutParams.MATCH_PARENT),
        )
        bar.addView(
            iconButton("abc_ic_clear_material", BaconReaderStrings.wikiFindClose, secondary) {
                close()
            },
            LinearLayout.LayoutParams(dp(activity, 44), ViewGroup.LayoutParams.MATCH_PARENT),
        )

        bar.visibility = View.GONE
        toolbarLayout.addView(
            bar,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(activity, 48)),
        )

        webView.setFindListener { activeMatchOrdinal, numberOfMatches, _ ->
            if (!isOpen || query.isEmpty()) return@setFindListener
            counter.text =
                if (numberOfMatches == 0) "0/0" else "${activeMatchOrdinal + 1}/$numberOfMatches"
        }
    }

    val isOpen: Boolean
        get() = bar.visibility == View.VISIBLE

    fun open() {
        bar.visibility = View.VISIBLE
        input.requestFocus()
        input.selectAll() // Typing replaces the last search.
        keyboard().showSoftInput(input, InputMethodManager.SHOW_IMPLICIT)
        find()
    }

    fun close() {
        main.removeCallbacks(findRunnable)
        hideKeyboard()
        bar.visibility = View.GONE
        webView.clearMatches()
    }

    /** A new page has loaded: the matches are found in it again. */
    fun onPageFinished() {
        if (isOpen) find()
    }

    private fun find() {
        query = currentQuery()
        if (query.isEmpty()) {
            webView.clearMatches()
            counter.text = ""
        } else {
            webView.findAllAsync(query)
        }
    }

    private fun move(forward: Boolean) {
        if (query.isEmpty()) return
        hideKeyboard()
        webView.findNext(forward)
    }

    private fun iconButton(
        drawable: String,
        description: String,
        color: ColorStateList,
        onClick: () -> Unit,
    ): ImageView {
        val button = ImageView(activity)
        button.contentDescription = description
        val id = activity.resources.getIdentifier(drawable, "drawable", activity.packageName)
        if (id != 0) {
            activity.getDrawable(id)?.mutate()?.let { icon ->
                icon.setTintList(color)
                button.setImageDrawable(icon)
            }
        }
        button.scaleType = ImageView.ScaleType.CENTER_INSIDE
        val value = TypedValue()
        if (
            activity.theme.resolveAttribute(
                android.R.attr.selectableItemBackgroundBorderless,
                value,
                true,
            ) && value.resourceId != 0
        ) {
            button.background = activity.getDrawable(value.resourceId)?.mutate()
        }
        button.setOnClickListener { onClick() }
        return button
    }

    private fun hideKeyboard() {
        keyboard().hideSoftInputFromWindow(input.windowToken, 0)
    }

    private fun keyboard() =
        activity.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager

    private fun currentQuery() = input.text.toString().trim()

    companion object {
        private const val FIND_DELAY_MS = 300L
        private val main = Handler(Looper.getMainLooper())

        /**
         * Weak values too: a bar holds its activity. It lives as long as its views, whose listeners
         * hold it.
         */
        private val bars = WeakHashMap<Activity, WeakReference<WikiFindBar>>()

        /**
         * The find bar of the browser, made under its toolbar the first time. Null when the screen
         * has no toolbar.
         */
        fun of(activity: Activity, webView: WebView): WikiFindBar? {
            val existing = existing(activity)
            if (existing != null && existing.webView === webView) return existing
            val toolbarLayout =
                activity.findViewById<View>(resourceId(activity, "toolbarLayout")) as? ViewGroup
                    ?: return null
            if (existing != null) toolbarLayout.removeView(existing.bar)
            val findBar = WikiFindBar(activity, webView, toolbarLayout)
            bars[activity] = WeakReference(findBar)
            return findBar
        }

        /** The browser's find bar if it was made, else null. */
        fun existing(activity: Activity): WikiFindBar? = bars[activity]?.get()

        /**
         * The id the patch adds to the app's resources as [name], for the e2e tests to find a view
         * by.
         */
        private fun resourceId(activity: Activity, name: String): Int {
            val id = activity.resources.getIdentifier(name, "id", activity.packageName)
            return if (id == 0) View.NO_ID else id
        }

        private fun themeColor(activity: Activity, attribute: Int, fallback: Int): Int {
            val array = activity.theme.obtainStyledAttributes(intArrayOf(attribute))
            try {
                return array.getColor(0, fallback)
            } finally {
                array.recycle()
            }
        }

        /** A color attribute of BaconReader's theme, such as the background of its lists. */
        private fun appColor(activity: Activity, attributeName: String, fallback: Int): Int {
            val attribute =
                activity.resources.getIdentifier(attributeName, "attr", activity.packageName)
            val value = TypedValue()
            if (attribute == 0 || !activity.theme.resolveAttribute(attribute, value, true)) {
                return fallback
            }
            if (value.resourceId != 0) return activity.getColor(value.resourceId)
            return value.data
        }

        private fun dp(context: Context, value: Int) =
            Math.round(
                TypedValue.applyDimension(
                    TypedValue.COMPLEX_UNIT_DIP,
                    value.toFloat(),
                    context.resources.displayMetrics,
                )
            )
    }
}
