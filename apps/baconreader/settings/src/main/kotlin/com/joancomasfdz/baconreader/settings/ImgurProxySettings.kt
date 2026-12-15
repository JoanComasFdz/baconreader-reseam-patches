// SPDX-FileCopyrightText: 2026 JoanComasFdz
// SPDX-License-Identifier: GPL-3.0-only

package com.joancomasfdz.baconreader.settings

import app.reseam.patch.settings.Choice
import app.reseam.patch.settings.SettingsGroup
import app.reseam.patch.settings.choice
import app.reseam.patch.settings.text

object ImgurProxySettings : SettingsGroup(BaconReaderStrings) {
    val imgurProxy by
        choice(
            default = "off",
            choices =
                listOf(
                    Choice("off", BaconReaderStrings.imgurProxyOff),
                    Choice("duckduckgo", BaconReaderStrings.imgurProxyDuckduckgo),
                    Choice("custom", BaconReaderStrings.imgurProxyCustom),
                ),
            key = "imgur_proxy.imgur_proxy",
            showValue = true,
        )

    val imgurProxyCustomUrl by text(default = "", key = "imgur_proxy.custom_url")
}
