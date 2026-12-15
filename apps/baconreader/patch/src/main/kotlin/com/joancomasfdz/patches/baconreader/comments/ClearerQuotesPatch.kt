// SPDX-FileCopyrightText: 2026 JoanComasFdz
// SPDX-License-Identifier: GPL-3.0-only

package com.joancomasfdz.patches.baconreader.comments

import app.reseam.patch.appEntry
import app.reseam.patch.klass
import app.reseam.patch.method
import app.reseam.patch.patch
import app.reseam.patch.point
import app.reseam.patch.redirectTo
import app.reseam.patch.settings.onAction
import app.reseam.patch.settings.onShown
import app.reseam.patch.settings.onSummary
import app.reseam.patch.settings.section
import com.joancomasfdz.baconreader.quotes.bindings.ClearerQuotes
import com.joancomasfdz.baconreader.settings.BaconReaderStrings
import com.joancomasfdz.baconreader.settings.ClearerQuotesSettings
import com.joancomasfdz.patches.baconreader.core.BACONREADER
import com.joancomasfdz.patches.baconreader.core.BACONREADER_PREMIUM
import com.joancomasfdz.patches.baconreader.core.SettingsPages
import com.joancomasfdz.patches.baconreader.core.baconReaderSettings

// BaconReader draws a quote with Android's default QuoteSpan: a 2 px pure blue line, 2 px from
// the text, which almost disappears on the dark themes. The line is now thicker, set apart from
// the text, and in a color the user picks: one of the theme's (user names' by default, as
// BaconReader
// draws them in comments) or one of Account colors'.
val clearerQuotes =
    patch(BaconReaderStrings.patchClearerQuotes) {
        description(BaconReaderStrings.patchClearerQuotesDescription)
        compatibleWith(BACONREADER, BACONREADER_PREMIUM)

        settings(
            baconReaderSettings,
            section(
                SettingsPages.Comments,
                BaconReaderStrings.sectionClearerQuotes,
                ClearerQuotesSettings.quoteLineColor,
                ClearerQuotesSettings.quoteLineColorChoice,
            ),
        )

        execute {
            // Theme attributes of BaconReader's, which its ThemeHelper holds for the theme in use.
            fun themeColor(name: String) =
                resources.id("attr", name) ?: error("attr/$name is missing")

            val userNames = themeColor("linkColor")
            val upvotes = themeColor("upvoteColor")
            val downvotes = themeColor("downvoteColor")
            val text = themeColor("textColor")
            appEntry {
                ClearerQuotes.init(
                    int(userNames.toInt()),
                    int(upvotes.toInt()),
                    int(downvotes.toInt()),
                    int(text.toInt()),
                )
            }
            // A row that opens the colors as circles, as Account colors does, over the choice that
            // keeps the color picked, which the settings don't show.
            onAction(ClearerQuotesSettings.quoteLineColor) { ClearerQuotes.pickColor(activity) }
            onSummary(ClearerQuotesSettings.quoteLineColor) {
                returnValue(ClearerQuotes.summary())
            }
            onShown(ClearerQuotesSettings.quoteLineColorChoice) { returnFalse() }
            quoteSpanSet.redirectTo(ClearerQuotes.setQuote)
        }
    }

// A <blockquote> of a comment's or post's HTML gets a new QuoteSpan, set over its text.
private val quoteSpanSet =
    klass("com.onelouder.baconreader.parser.RedditSpannerBase")
        .method("appendElementInternal")
        .point { newInstance("android.text.style.QuoteSpan") }
        .next {
            invokeVirtual {
                owner("android.text.SpannableStringBuilder")
                name("setSpan")
            }
        }
