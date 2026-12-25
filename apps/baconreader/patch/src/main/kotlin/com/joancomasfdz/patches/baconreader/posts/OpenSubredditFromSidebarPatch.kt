// SPDX-FileCopyrightText: 2026 JoanComasFdz
// SPDX-License-Identifier: GPL-3.0-only

package com.joancomasfdz.patches.baconreader.posts

import app.reseam.patch.before
import app.reseam.patch.field
import app.reseam.patch.klass
import app.reseam.patch.method
import app.reseam.patch.patch
import com.joancomasfdz.baconreader.opensubreddit.bindings.OpenSubreddit
import com.joancomasfdz.baconreader.settings.BaconReaderStrings
import com.joancomasfdz.patches.baconreader.core.BACONREADER
import com.joancomasfdz.patches.baconreader.core.BACONREADER_PREMIUM
import com.joancomasfdz.patches.baconreader.core.baconReaderSettings

private const val SIDEBAR_FRAGMENT = "com.onelouder.baconreader.SidebarFragment"

// A search for a subreddit shows its sidebar, where the only way to its posts is the arrow next to
// its name, an icon with no text that looks like the search's own button. "Open in Browser" leaves
// the app.
val openSubredditFromSidebar =
    patch(BaconReaderStrings.patchOpenSubredditFromSidebar) {
        description(BaconReaderStrings.patchOpenSubredditFromSidebarDescription)
        compatibleWith(BACONREADER, BACONREADER_PREMIUM)
        dependsOn(baconReaderSettings)

        execute {
            initSubreddit.before {
                OpenSubreddit.addOpenButton(thisObject.field(subscribe), param(0))
            }
        }
    }

// Fills the sidebar screen once the subreddit's about data has loaded.
private val initSubreddit = klass(SIDEBAR_FRAGMENT).method("initSubreddit")

private val subscribe = klass(SIDEBAR_FRAGMENT).field("subscribeOperationView")
