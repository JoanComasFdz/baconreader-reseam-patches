// SPDX-FileCopyrightText: 2026 JoanComasFdz
// SPDX-License-Identifier: GPL-3.0-only

package com.joancomasfdz.baconreader.settings

import app.reseam.patch.settings.Choice
import app.reseam.patch.settings.SettingsGroup
import app.reseam.patch.settings.action
import app.reseam.patch.settings.choice

object ClearerQuotesSettings : SettingsGroup(BaconReaderStrings) {
    /** Opens the circles to pick [quoteLineColorChoice] with, and shows its name. */
    val quoteLineColor by action(key = "clearer_quotes.pick_quote_line_color")

    /**
     * The color picked, hidden: the theme's colors first, then Account colors' palette (common's
     * ColorPalette keys). A choice, so that settings export and import carry it.
     */
    val quoteLineColorChoice by
        choice(
            default = "user_names",
            choices =
                listOf(
                    Choice("user_names", BaconReaderStrings.quoteLineColorUserNames),
                    Choice("upvotes", BaconReaderStrings.quoteLineColorUpvotes),
                    Choice("downvotes", BaconReaderStrings.quoteLineColorDownvotes),
                    Choice("text", BaconReaderStrings.quoteLineColorText),
                    Choice("red", BaconReaderStrings.accountColorRed),
                    Choice("pink", BaconReaderStrings.accountColorPink),
                    Choice("purple", BaconReaderStrings.accountColorPurple),
                    Choice("indigo", BaconReaderStrings.accountColorIndigo),
                    Choice("blue", BaconReaderStrings.accountColorBlue),
                    Choice("cyan", BaconReaderStrings.accountColorCyan),
                    Choice("teal", BaconReaderStrings.accountColorTeal),
                    Choice("green", BaconReaderStrings.accountColorGreen),
                    Choice("lime", BaconReaderStrings.accountColorLime),
                    Choice("yellow", BaconReaderStrings.accountColorYellow),
                    Choice("orange", BaconReaderStrings.accountColorOrange),
                    Choice("brown", BaconReaderStrings.accountColorBrown),
                ),
            key = "clearer_quotes.quote_line_color",
            showValue = true,
        )
}
