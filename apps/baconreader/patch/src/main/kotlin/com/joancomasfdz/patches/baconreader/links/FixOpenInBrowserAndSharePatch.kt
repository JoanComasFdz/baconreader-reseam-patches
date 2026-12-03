// SPDX-FileCopyrightText: 2026 JoanComasFdz
// SPDX-License-Identifier: GPL-3.0-only

package com.joancomasfdz.patches.baconreader.links

import app.reseam.patch.before
import app.reseam.patch.field
import app.reseam.patch.klass
import app.reseam.patch.method
import app.reseam.patch.patch
import com.joancomasfdz.baconreader.browsermenu.bindings.FixOpenInBrowserAndShare
import com.joancomasfdz.baconreader.settings.BaconReaderStrings
import com.joancomasfdz.patches.baconreader.core.BACONREADER
import com.joancomasfdz.patches.baconreader.core.BACONREADER_PREMIUM

// BaconReader's browser follows a tapped link inside itself, but its "Open in Browser" and "Share"
// always use the address the screen was opened with. "Open in Browser" also asks LinkDispatcher to
// force the browser, and LinkDispatcher's browser is BaconReader's own: a Reddit page opened that
// way comes back to the same screen.
val fixOpenInBrowserAndShare =
    patch(BaconReaderStrings.patchFixOpenInBrowserAndShare) {
        description(BaconReaderStrings.patchFixOpenInBrowserAndShareDescription)
        compatibleWith(BACONREADER, BACONREADER_PREMIUM)

        execute {
            val openId =
                resources.id("id", "action_browser")?.toInt() ?: error("id/action_browser missing")
            val shareId =
                resources.id("id", "action_share")?.toInt() ?: error("id/action_share missing")

            menuItemSelected.before {
                whenTrue(
                    FixOpenInBrowserAndShare.onMenuItem(
                        thisObject,
                        param(0),
                        thisObject.field(browser),
                        int(openId),
                        int(shareId),
                    )
                ) {
                    returnTrue()
                }
            }
        }
    }

private val browserActivity = klass("com.onelouder.baconreader.BrowserActivity")
private val menuItemSelected =
    browserActivity.method("onOptionsItemSelected") { params("android.view.MenuItem") }
private val browser = browserActivity.field("browser")
