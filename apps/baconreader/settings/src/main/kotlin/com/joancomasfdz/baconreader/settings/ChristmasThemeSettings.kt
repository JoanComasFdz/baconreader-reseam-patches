// SPDX-FileCopyrightText: 2026 JoanComasFdz
// SPDX-License-Identifier: GPL-3.0-only

package com.joancomasfdz.baconreader.settings

import app.reseam.patch.settings.Choice
import app.reseam.patch.settings.SettingsGroup
import app.reseam.patch.settings.choice

object ChristmasThemeSettings : SettingsGroup(BaconReaderStrings) {
    val christmasTheme by
        choice(
            default = "1",
            choices =
                listOf(
                    Choice("0", BaconReaderStrings.christmasThemeOff),
                    Choice("1", BaconReaderStrings.christmasThemeSeason),
                    Choice("2", BaconReaderStrings.christmasThemeAllYear),
                ),
            key = "christmas_theme.christmas_theme",
            showValue = true,
        )
}
