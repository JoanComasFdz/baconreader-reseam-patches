// SPDX-FileCopyrightText: 2026 ReVanced contributors
// SPDX-FileCopyrightText: 2026 JoanComasFdz
// SPDX-License-Identifier: GPL-3.0-only

package com.joancomasfdz.patches.baconreader.misc

import app.reseam.patch.after
import app.reseam.patch.before
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.buildInstructions
import app.reseam.patch.dex.regA
import app.reseam.patch.field
import app.reseam.patch.klass
import app.reseam.patch.method
import app.reseam.patch.patch
import app.reseam.patch.point
import com.joancomasfdz.baconreader.requesterrors.bindings.RequestErrors
import com.joancomasfdz.baconreader.settings.BaconReaderStrings
import com.joancomasfdz.patches.baconreader.core.BACONREADER
import com.joancomasfdz.patches.baconreader.core.BACONREADER_PREMIUM
import com.joancomasfdz.patches.baconreader.core.baconReaderSettings

private const val IO_EXCEPTION = "java.io.IOException"

// Every Reddit request catches its IOException and throws a new one with the message saying that
// BaconReader stopped working in July 2023. The app's own errors are useful ("reddit: 404 Not
// Found", Reddit's explanation, a dropped connection, parse errors; Reddit requests have no
// timeout), so the handler throws the caught error again instead.
//
// BaconReader also shows every 403 as "This subreddit is private". Reddit answers 403 to every
// request without a login too, and hides NSFW subreddits in apps from users who moderate none.
val showRequestErrors =
    patch(BaconReaderStrings.patchShowRequestErrors) {
        description(BaconReaderStrings.patchShowRequestErrorsDescription)
        compatibleWith(BACONREADER, BACONREADER_PREMIUM)
        dependsOn(baconReaderSettings)

        execute {
            // The handler is new-instance, const-string, invoke-direct and throw. The engine has no
            // edit that removes a catch block, so it becomes move-exception and throw.
            val method = farewellThrow.method.method
            val throwIndex = farewellThrow.index
            val exception =
                farewellThrow.instruction.regA ?: error("The farewell throw has no register")
            method.removeInstructions(throwIndex - 2, 2)
            method.replaceInstruction(
                throwIndex - 3,
                buildInstructions { moveException(exception) }.single(),
            )

            redditError.before {
                capture("message").assign(RequestErrors.explain(capture("message")))
            }
            sidebarRefused.before {
                RequestErrors.onSidebarRefused(thisObject.field(sidebar), param(0))
            }
            addToLinkset.before { RequestErrors.onListingLoaded(param(0), param(1)) }
            feedLoaded.after { RequestErrors.onFeedLoaded(thisObject.field(feedAdapter)) }
            feedRefused.before {
                whenTrue(RequestErrors.onFeedRefused(thisObject.field(feedAdapter), param(0))) {
                    returnVoid()
                }
            }
        }
    }

// The task of every Reddit API request, an anonymous class in RedditApi.request. Its IOException
// handler throws the farewell message.
private val farewellThrow =
    klass("com.onelouder.baconreader.reddit.RedditApi\$1").method("runTask").point(
        "farewellThrow"
    ) {
        newInstance(IO_EXCEPTION)
        then { stringContains("bittersweet news") }
        then { invokeDirect { owner(IO_EXCEPTION) } }
        then { opcode(Opcode.THROW) }
    }

// Throws the error of an answer other than 200 to 299: "reddit: 403 Blocked".
private val redditError =
    klass("com.onelouder.baconreader.reddit.RedditApi")
        .method("httpRequest")
        .point("redditError") { invokeDirect { owner(IO_EXCEPTION) } }
        .captureArgumentAs("message", 1)

// The listener of the subreddit's about, an anonymous class in SidebarFragment.loadSubreddit.
private const val SIDEBAR_LISTENER = "com.onelouder.baconreader.SidebarFragment\$1"

private val sidebarRefused = klass(SIDEBAR_LISTENER).method("onCancel")

private val sidebar = klass(SIDEBAR_LISTENER).field("this\$0")

// Adds a page of posts from Reddit to a feed.
private val addToLinkset =
    klass("com.onelouder.baconreader.data.LinksetManager").method("addToLinkset")

// The listener of the post list's feed.
private const val FEED_LISTENER = "com.onelouder.baconreader.adapters.LinksAdapter\$doLoadMore\$1"

private val feedLoaded =
    klass(FEED_LISTENER).method("onComplete") {
        params("com.onelouder.baconreader.data.LinksetManager\$LinksetResult")
    }

private val feedRefused = klass(FEED_LISTENER).method("onCancel")

private val feedAdapter = klass(FEED_LISTENER).field("this\$0")
