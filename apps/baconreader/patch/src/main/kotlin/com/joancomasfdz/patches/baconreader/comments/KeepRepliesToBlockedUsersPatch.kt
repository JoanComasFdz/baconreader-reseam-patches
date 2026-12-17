// SPDX-FileCopyrightText: 2026 JoanComasFdz
// SPDX-License-Identifier: GPL-3.0-only

package com.joancomasfdz.patches.baconreader.comments

import app.reseam.patch.after
import app.reseam.patch.field
import app.reseam.patch.klass
import app.reseam.patch.method
import app.reseam.patch.patch
import app.reseam.patch.point
import app.reseam.patch.redirectTo
import com.joancomasfdz.baconreader.common.bindings.BlockedComments
import com.joancomasfdz.baconreader.settings.BaconReaderStrings
import com.joancomasfdz.patches.baconreader.core.BACONREADER
import com.joancomasfdz.patches.baconreader.core.BACONREADER_PREMIUM
import com.joancomasfdz.patches.baconreader.core.baconReaderSettings

private const val COMMENT_HOLDER = "com.onelouder.baconreader.adapters.CommentHolder"

private const val COMMENT = "com.onelouder.baconreader.reddit.Comment"

// With "Hide Blocked User comments" on, BaconReader leaves a blocked user's comment out of the
// thread, and every reply under it with it. The comment now stays, as a placeholder with no author,
// text or awards, and its replies show.
val keepRepliesToBlockedUsers =
    patch(BaconReaderStrings.patchKeepRepliesToBlockedUsers) {
        description(BaconReaderStrings.patchKeepRepliesToBlockedUsersDescription)
        compatibleWith(BACONREADER, BACONREADER_PREMIUM)
        dependsOn(baconReaderSettings)

        execute {
            // The thread keeps the blocked user's comment, and goes on into its replies.
            hideBlockedComment.redirectTo(BlockedComments.hideBlockedComment)
            // Its text is the placeholder: the row shows the comment's body_html.
            bodyHtml.after {
                capture("html").assign(BlockedComments.html(param(0), capture("html")))
            }
            // Its author line and awards are hidden, and shown again for the next comment the row
            // draws.
            updateView.after {
                BlockedComments.showAuthor(
                    thisObject.field(holderComment),
                    thisObject.field(authorLine),
                    thisObject.field(awards),
                )
            }
        }
    }

// Flattens a comment tree into the thread's rows, leaving out a blocked user's comment and its
// replies while "Hide Blocked User comments" is on.
private val hideBlockedComment =
    klass("com.onelouder.baconreader.data.ThreadManager").method("flattenReplies").point(
        "hideBlockedComment"
    ) {
        invokeStatic {
            owner("com.onelouder.baconreader.Preferences")
            name("getHideBlockedUserComments")
        }
    }

// Draws a comment's row: its author line, its text (body_html) and its awards.
private val updateView = klass(COMMENT_HOLDER).method("updateView")

private val bodyHtml =
    updateView
        .point("bodyHtml") {
            field {
                owner(COMMENT)
                name("body_html")
            }
        }
        .captureAs("html")

private val holderComment = klass(COMMENT_HOLDER).field("comment")
private val authorLine = klass(COMMENT_HOLDER).field("commentSubText")
private val awards = klass(COMMENT_HOLDER).field("awardLayout")
