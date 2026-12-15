// SPDX-FileCopyrightText: 2026 JoanComasFdz
// SPDX-License-Identifier: GPL-3.0-only

package com.joancomasfdz.baconreader.common

import com.joancomasfdz.baconreader.settings.BaconReaderStrings

/**
 * The colors a patch lets you pick, as "Account colors" shows them: [key] is the value a setting
 * saves, [name] what describes it to TalkBack and the tests.
 */
object ColorPalette {
    class Entry(val key: String, val color: Int, val name: String)

    val colors: List<Entry>
        get() =
            listOf(
                Entry("red", 0xFFF44336.toInt(), BaconReaderStrings.accountColorRed),
                Entry("pink", 0xFFE91E63.toInt(), BaconReaderStrings.accountColorPink),
                Entry("purple", 0xFF9C27B0.toInt(), BaconReaderStrings.accountColorPurple),
                Entry("indigo", 0xFF3F51B5.toInt(), BaconReaderStrings.accountColorIndigo),
                Entry("blue", 0xFF2196F3.toInt(), BaconReaderStrings.accountColorBlue),
                Entry("cyan", 0xFF00BCD4.toInt(), BaconReaderStrings.accountColorCyan),
                Entry("teal", 0xFF009688.toInt(), BaconReaderStrings.accountColorTeal),
                Entry("green", 0xFF4CAF50.toInt(), BaconReaderStrings.accountColorGreen),
                Entry("lime", 0xFFCDDC39.toInt(), BaconReaderStrings.accountColorLime),
                Entry("yellow", 0xFFFFEB3B.toInt(), BaconReaderStrings.accountColorYellow),
                Entry("orange", 0xFFFF9800.toInt(), BaconReaderStrings.accountColorOrange),
                Entry("brown", 0xFF795548.toInt(), BaconReaderStrings.accountColorBrown),
            )

    /** The color saved as [key], or null for a key that isn't one of [colors]. */
    fun colorOf(key: String?): Int? = colors.firstOrNull { it.key == key }?.color
}
