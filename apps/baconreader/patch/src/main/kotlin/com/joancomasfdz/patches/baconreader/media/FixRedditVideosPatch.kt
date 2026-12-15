// SPDX-FileCopyrightText: 2026 JoanComasFdz
// SPDX-License-Identifier: GPL-3.0-only

package com.joancomasfdz.patches.baconreader.media

import app.reseam.patch.Type
import app.reseam.patch.after
import app.reseam.patch.field
import app.reseam.patch.klass
import app.reseam.patch.method
import app.reseam.patch.patch
import com.joancomasfdz.baconreader.redditvideos.bindings.FixRedditVideos
import com.joancomasfdz.baconreader.settings.BaconReaderStrings
import com.joancomasfdz.patches.baconreader.core.BACONREADER
import com.joancomasfdz.patches.baconreader.core.BACONREADER_PREMIUM
import com.joancomasfdz.patches.baconreader.core.baconReaderSettings

private const val REDDIT_VIDEO = "com.onelouder.baconreader.reddit.RedditVideo"

// BaconReader plays a Reddit video by its HLS playlist. Reddit's newer videos have none, only a
// DASH playlist, and v.redd.it answers 403 for the HLS playlist their post still names.
val fixRedditVideos =
    patch(BaconReaderStrings.patchFixRedditVideos) {
        description(BaconReaderStrings.patchFixRedditVideosDescription)
        compatibleWith(BACONREADER, BACONREADER_PREMIUM)
        dependsOn(baconReaderSettings)

        execute {
            // The DASH playlist, when the video has one, instead of the HLS one.
            getUrl.after {
                returnValue(FixRedditVideos.playUrl(thisObject.field(dashUrl), result))
            }
        }
    }

// The URL PostMediaHandler plays a Reddit video by: the first of its HLS, DASH, fallback and
// scrubber URLs that is set.
private val getUrl = klass(REDDIT_VIDEO).method("getUrl") { returns(Type.String) }
private val dashUrl = klass(REDDIT_VIDEO).field("dashUrl")
