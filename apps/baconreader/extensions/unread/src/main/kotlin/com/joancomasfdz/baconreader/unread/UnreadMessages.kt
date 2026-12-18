// SPDX-FileCopyrightText: 2026 ReVanced contributors
// SPDX-FileCopyrightText: 2026 JoanComasFdz
// SPDX-License-Identifier: GPL-3.0-only

@file:JvmName("UnreadMessages")

package com.joancomasfdz.baconreader.unread

import android.app.NotificationManager
import android.content.Context
import app.reseam.runtime.Export
import com.joancomasfdz.baconreader.common.ErrorDialog
import com.joancomasfdz.baconreader.common.InboxChats
import com.onelouder.baconreader.BaconReader
import com.onelouder.baconreader.connectivity.Tasks
import com.onelouder.baconreader.data.MessageManager
import com.onelouder.baconreader.reddit.Comment
import com.onelouder.baconreader.reddit.Listing
import com.onelouder.baconreader.reddit.Message
import com.onelouder.baconreader.reddit.RedditApi
import java.lang.reflect.InvocationTargetException

// The orange inbox envelope of the drawer only followed the messages the inbox or the background
// check loaded, so it stayed orange after the last unread message was marked as read. "Mark read"
// now asks Reddit whether unread messages are left, and updates the envelope. Only the inbox's
// first page sets it: a later page with no unread message turned it back to normal while the first
// page had some. And the unread messages past the first page, which the inbox doesn't show, are
// marked as read when it opens: nothing else could, so one old unread message kept it orange.

private const val TAG = "UnreadMessages"

// The app's notification of new messages, from CheckMessagesExecutor.
private const val NOTIFICATION_ID = 1

// The most messages Reddit sends in one page.
private const val MAX_LIMIT = 100

// True while the page the inbox just got is its first.
private var firstPage = false

/**
 * Injected before the inbox adds a page to its list, which it empties on each new load (opening it,
 * a tab change, Refresh): an empty list gets the first page.
 */
@Export
fun onInboxPage(items: List<*>?) {
    firstPage = items.isNullOrEmpty()
}

/**
 * Replaces MessageManager.receiveInbox(page, open), called for each page of the inbox's "All" tab:
 * only its first page sets the envelope, then the unread messages it doesn't hold are marked as
 * read.
 */
@Export
fun receiveInbox(page: List<*>?, open: Boolean) {
    if (!firstPage) return
    firstPage = false
    @Suppress("UNCHECKED_CAST") val messages = (page ?: emptyList<Any>()) as List<Message>
    try {
        MessageManager.receiveInbox(messages, open)
    } catch (exception: Exception) {
        ErrorDialog.report(TAG, "Could not update the inbox envelope", exception)
    }
    markHiddenUnread(BaconReader.getApplication(), messages)
}

/**
 * Replaces InboxHelper.setPostStatus, "Mark read": marks the message as read on Reddit, then
 * updates the envelope.
 */
@Export
fun setPostStatus(context: Context?, message: Message?) {
    if (context == null || message == null) return
    try {
        if (message.getNew() != true) return
        message.setNew(false)
        val app = context.applicationContext
        post(app, "api/read_message", mapOf("id" to message.name))
    } catch (exception: Exception) {
        ErrorDialog.report(TAG, "Could not mark the message as read", cause(exception))
    }
}

/**
 * Asks Reddit for the unread messages and marks as read the ones the inbox's first page doesn't
 * hold, then updates the envelope. Chat messages, kept apart from the inbox, stay unread.
 */
private fun markHiddenUnread(context: Context, page: List<Message>) {
    try {
        val shown = page.mapTo(HashSet()) { it.name }
        RedditApi.getMessages(
            context,
            "unread",
            null,
            null,
            MAX_LIMIT,
            object : Tasks.OnCompleteListener<Listing>() {
                override fun onComplete(result: Listing?) {
                    try {
                        val messages = result?.getChildren(Message::class.java) ?: return
                        val hidden =
                            messages
                                .filter {
                                    it.name !in shown &&
                                        !InboxChats.isChat(it.subject, it is Comment)
                                }
                                .joinToString(",") { it.name }
                        if (hidden.isEmpty()) return
                        post(context, "api/read_message", mapOf("id" to hidden))
                    } catch (exception: Exception) {
                        ErrorDialog.report(
                            TAG,
                            "Could not read the unread messages",
                            cause(exception),
                        )
                    }
                }

                override fun onCancel(error: String?) {
                    ErrorDialog.report(TAG, "Could not check the unread messages: $error")
                }
            },
        )
    } catch (exception: Exception) {
        ErrorDialog.report(TAG, "Could not check the unread messages", exception)
    }
}

/** A POST through the app's own request code, as its "Mark read" does, then the unread check. */
private fun post(context: Context, path: String, params: Map<String, String?>) {
    // Private: its public callers don't take a listener, so the check couldn't wait for it.
    val redditPost =
        RedditApi::class.java.declaredMethods.firstOrNull {
            it.name == "redditPost" && it.parameterTypes.size == 5
        } ?: throw NoSuchMethodException("RedditApi.redditPost")
    redditPost.isAccessible = true
    redditPost.invoke(
        null,
        context,
        path,
        HashMap(params),
        null,
        object : Tasks.OnCompleteListener<Any?>() {
            override fun onComplete(result: Any?) {
                checkUnread(context)
            }

            override fun onCancel(error: String?) {
                ErrorDialog.report(TAG, "Could not mark the message as read ($path): $error")
                checkUnread(context)
            }
        },
    )
}

/**
 * Asks Reddit for the unread messages with the request of the app's background check,
 * message/unread, and updates the envelope. Chat messages, which the Reddit chat patch counts
 * apart, don't make it orange.
 */
private fun checkUnread(context: Context) {
    try {
        RedditApi.getMessages(
            context,
            "unread",
            null,
            null,
            if (InboxChats.separate) MAX_LIMIT else 1,
            object : Tasks.OnCompleteListener<Listing>() {
                override fun onComplete(result: Listing?) {
                    try {
                        val messages = result?.getChildren(Message::class.java) ?: return
                        val hasUnread = messages.any {
                            !InboxChats.isChat(it.subject, it is Comment)
                        }
                        MessageManager.setNewMessages(hasUnread)
                        if (!hasUnread) {
                            val notifications =
                                context.getSystemService(Context.NOTIFICATION_SERVICE)
                                    as NotificationManager
                            notifications.cancel(NOTIFICATION_ID)
                        }
                    } catch (exception: Exception) {
                        ErrorDialog.report(TAG, "Could not read the unread messages", exception)
                    }
                }

                override fun onCancel(error: String?) {
                    ErrorDialog.report(TAG, "Could not check the unread messages: $error")
                }
            },
        )
    } catch (exception: Exception) {
        ErrorDialog.report(TAG, "Could not check the unread messages", exception)
    }
}

/** The error inside a reflection call. */
private fun cause(exception: Exception): Throwable =
    (exception as? InvocationTargetException)?.cause ?: exception
