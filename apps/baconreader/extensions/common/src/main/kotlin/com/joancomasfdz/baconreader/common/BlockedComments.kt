// SPDX-FileCopyrightText: 2026 JoanComasFdz
// SPDX-License-Identifier: GPL-3.0-only

package com.joancomasfdz.baconreader.common

import android.text.TextUtils
import android.view.View
import app.reseam.runtime.Export
import com.joancomasfdz.baconreader.settings.BaconReaderStrings
import com.onelouder.baconreader.Preferences
import com.onelouder.baconreader.reddit.Comment

/**
 * Keep replies to blocked users.
 *
 * With BaconReader's "Hide Blocked User comments" on, a blocked user's comment was left out of the
 * thread with every reply under it. The thread now keeps the comment, and its replies show, but the
 * comment's row shows only "Comment from a blocked user": no author line, no text, no media, no
 * awards. With the setting off, BaconReader shows the comment as any other, as before. In common,
 * as Embed comment images leaves such a comment's media out too.
 */
object BlockedComments {
    /**
     * Replaces Preferences.getHideBlockedUserComments() in ThreadManager.flattenReplies: a blocked
     * user's comment stays in the thread, with its replies.
     */
    @Export @JvmStatic fun hideBlockedComment(): Boolean = false

    /** Whether the row of [comment] stands in for a blocked user's comment. */
    @JvmStatic
    fun isCensored(comment: Any?): Boolean =
        comment is Comment && comment.author_is_blocked && Preferences.getHideBlockedUserComments()

    /**
     * After CommentHolder.updateView reads the comment's body_html: the placeholder's, in Reddit's
     * escaped HTML.
     */
    @Export
    @JvmStatic
    fun html(comment: Any?, bodyHtml: String?): String? {
        if (!isCensored(comment)) return bodyHtml
        val text = TextUtils.htmlEncode(BaconReaderStrings.blockedUserComment)
        return TextUtils.htmlEncode("<div class=\"md\"><p><em>$text</em></p></div>")
    }

    /** The markdown Embed comment images reads a comment's media from: none for a placeholder. */
    @Export
    @JvmStatic
    fun markdown(comment: Any?, markdown: String?): String? =
        if (isCensored(comment)) null else markdown

    /**
     * At the end of CommentHolder.updateView: the author line and the awards of a blocked user's
     * comment are hidden. The row is reused for other comments, so the author line shows again for
     * them; the app sets the awards' own.
     */
    @Export
    @JvmStatic
    fun showAuthor(comment: Any?, authorLine: View?, awards: View?) {
        val censored = isCensored(comment)
        authorLine?.visibility = if (censored) View.GONE else View.VISIBLE
        if (censored) awards?.visibility = View.GONE
    }
}
