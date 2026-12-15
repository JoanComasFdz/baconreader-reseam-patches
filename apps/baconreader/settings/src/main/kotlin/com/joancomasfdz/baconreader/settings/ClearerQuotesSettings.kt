// SPDX-FileCopyrightText: 2026 JoanComasFdz
// SPDX-License-Identifier: GPL-3.0-only

package com.joancomasfdz.baconreader.settings

import app.reseam.patch.settings.Choice
import app.reseam.patch.settings.SettingsGroup
import app.reseam.patch.settings.choice

object ClearerQuotesSettings : SettingsGroup(BaconReaderStrings) {
    /** The theme's colors first, then Account colors' palette (common's ColorPalette keys). */
    val quoteLineColor by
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
