// SPDX-FileCopyrightText: 2026 ReVanced contributors
// SPDX-FileCopyrightText: 2026 JoanComasFdz
// SPDX-License-Identifier: GPL-3.0-only

package com.joancomasfdz.patches.baconreader.inbox

import app.reseam.patch.before
import app.reseam.patch.dex.Opcode
import app.reseam.patch.field
import app.reseam.patch.klass
import app.reseam.patch.method
import app.reseam.patch.patch
import app.reseam.patch.point
import app.reseam.patch.redirectTo
import app.reseam.patch.replace
import app.reseam.patch.skipWhen
import com.joancomasfdz.baconreader.settings.BaconReaderStrings
import com.joancomasfdz.baconreader.unread.bindings.UnreadMessages
import com.joancomasfdz.patches.baconreader.core.BACONREADER
import com.joancomasfdz.patches.baconreader.core.BACONREADER_PREMIUM
import com.joancomasfdz.patches.baconreader.core.baconReaderSettings

private const val INBOX_HELPER = "com.onelouder.baconreader.adapters.InboxHelper"

// "Mark read" only told Reddit, and never turned the orange inbox envelope back to normal. And
// Reddit answers api/unread_message with 404, so "Mark unread" did nothing.
val fixUnreadMessages =
    patch(BaconReaderStrings.patchFixUnreadMessages) {
        description(BaconReaderStrings.patchFixUnreadMessagesDescription)
        compatibleWith(BACONREADER, BACONREADER_PREMIUM)
        dependsOn(baconReaderSettings)

        execute {
            setPostStatus.replace {
                UnreadMessages.setPostStatus(thisObject.field(inboxActivity), param(0))
                returnVoid()
            }
            markUnreadItem.skipWhen { bool(true) }

            // The envelope followed every page of the inbox, so a page with no unread message
            // turned it back to normal, and an unread message past the first page kept it orange
            // with nothing to mark as read.
            inboxPage.before {
                UnreadMessages.onInboxPage(thisObject.field(inboxPageAdapter).field(adapterItems))
            }
            receiveInbox.redirectTo(UnreadMessages.receiveInbox)
        }
    }

private val inboxHelper = klass(INBOX_HELPER)

private val inboxActivity = inboxHelper.field("activity")

// "Mark read" and "Mark unread" of an inbox item.
private val setPostStatus = inboxHelper.method("setPostStatus")

// Fills the menu of an inbox item: menu.add(new InboxMenuItem(4, R.string.menu_mark_unread_title)),
// whose result isn't used. 4 is the item's type, which the menu's click handler switches on.
private val markUnreadItem =
    inboxHelper.method("onOpen").point("markUnreadItem") {
        literal(4)
        then { opcode(Opcode.CONST) }
        then { invokeDirect { owner("$INBOX_HELPER\$InboxMenuItem") } }
        then { invokeVirtual { name("add") } }
    }

private const val INBOX_PAGE = "com.onelouder.baconreader.adapters.InboxAdapter\$1"

// A page of the inbox arrives: items.addAll(page), into the list the inbox empties on each new load
// (opening it, a tab change, Refresh).
private val inboxPage =
    klass(INBOX_PAGE)
        .method("onComplete") { params("com.onelouder.baconreader.reddit.Listing") }
        .point("inboxPage") {
            invokeInterface {
                owner("java.util.List")
                name("addAll")
            }
        }

private val inboxPageAdapter = klass(INBOX_PAGE).field("this\$0")

private val adapterItems = klass("com.onelouder.baconreader.adapters.StateAdapter").field("items")

// A page of the inbox's "All" tab sets the envelope: MessageManager.receiveInbox(page, true).
private val receiveInbox =
    klass(INBOX_PAGE)
        .method("onComplete") { params("com.onelouder.baconreader.reddit.Listing") }
        .point("receiveInbox") {
            invokeStatic {
                owner("com.onelouder.baconreader.data.MessageManager")
                name("receiveInbox")
            }
        }
