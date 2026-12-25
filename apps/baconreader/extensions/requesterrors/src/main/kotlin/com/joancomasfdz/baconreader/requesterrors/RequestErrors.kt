// SPDX-FileCopyrightText: 2026 JoanComasFdz
// SPDX-License-Identifier: GPL-3.0-only

@file:JvmName("RequestErrors")

package com.joancomasfdz.baconreader.requesterrors

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.widget.TextView
import app.reseam.runtime.Export
import com.joancomasfdz.baconreader.settings.BaconReaderStrings
import com.onelouder.baconreader.RequestMethod
import com.onelouder.baconreader.adapters.LinksAdapter
import com.onelouder.baconreader.data.LinksetKey
import com.onelouder.baconreader.data.SessionManager
import com.onelouder.baconreader.data.SessionToken
import com.onelouder.baconreader.reddit.Link
import com.onelouder.baconreader.reddit.Listing
import com.onelouder.baconreader.reddit.RedditApi
import java.util.Collections
import java.util.WeakHashMap
import kotlin.concurrent.thread
import org.json.JSONObject

private const val TAG = "RequestErrors"

/** What BaconReader shows for every feed Reddit refuses with a 403. */
private const val PRIVATE = "This subreddit is private"

/**
 * Where Reddit's placeholder is posted, "Go to Reddit to view mature content": the only post it
 * sends of an NSFW subreddit it hides.
 */
private const val PLACEHOLDER_SUBREDDIT = "u_redditmaturecontent"

/** The feeds whose last page from Reddit had no posts, before BaconReader's own filters. */
private val emptyFeeds = feedSet()

/** The feeds for which Reddit sent only its placeholder. */
private val hiddenFeeds = feedSet()

private fun feedSet(): MutableSet<LinksetKey> =
    Collections.synchronizedSet(Collections.newSetFromMap(WeakHashMap()))

/**
 * The error of a failed Reddit request: Reddit refuses every request without a login with a 403,
 * which BaconReader shows as a private subreddit.
 */
@Export
fun explain(error: String?): String? =
    if (error?.startsWith("reddit: 403") == true && SessionManager.getToken() == null) {
        BaconReaderStrings.requestErrorLoggedOut
    } else {
        error
    }

/** The sidebar shows only 403 errors, as a private subreddit, and no text for any other. */
@Export
fun onSidebarRefused(sidebar: Any?, error: String?) {
    if (sidebar == null || error != BaconReaderStrings.requestErrorLoggedOut) return
    try {
        val field = sidebar.javaClass.getDeclaredField("errorTextView")
        field.isAccessible = true
        (field.get(sidebar) as TextView?)?.text = error
    } catch (exception: ReflectiveOperationException) {
        Log.w(TAG, "Could not show the sidebar's error", exception)
    }
}

/**
 * Remembers whether Reddit sent any posts: BaconReader's filters can empty a feed too. Takes out
 * its placeholder for a hidden NSFW subreddit, whose feed then shows "No data" and why.
 */
@Export
fun onListingLoaded(key: LinksetKey?, listing: Listing?) {
    if (key == null || listing == null) return
    // An equal key from before would keep the entry only as long as that key lives.
    emptyFeeds.remove(key)
    hiddenFeeds.remove(key)
    val links = listing.getChildren(Link::class.java)
    if (links.isNullOrEmpty()) {
        emptyFeeds.add(key)
    } else if (isPlaceholder(key, links)) {
        val data = listing.data as Listing.ListingData
        data.children = ArrayList()
        data.after = null
        hiddenFeeds.add(key)
    }
}

private fun isPlaceholder(key: LinksetKey, links: List<Link>): Boolean {
    val feed = key.redditId?.takeIf { it.isPureSubreddit }?.name ?: return false
    return !feed.equals(PLACEHOLDER_SUBREDDIT, ignoreCase = true) &&
        links.all { it.subreddit.equals(PLACEHOLDER_SUBREDDIT, ignoreCase = true) }
}

/** Reddit sends an NSFW subreddit without its posts to those it doesn't let see them in apps. */
@Export
fun onFeedLoaded(adapter: LinksAdapter?) {
    if (adapter == null) return
    val key = LinksAdapter.`access$getLinksetKey$p`(adapter)
    if (key in hiddenFeeds) {
        showNsfwDetails(adapter)
    } else if (key in emptyFeeds) {
        ifNsfw(adapter) { nsfw -> if (nsfw) showNsfwDetails(adapter) }
    }
}

private fun showNsfwDetails(adapter: LinksAdapter) {
    if (!LinksAdapter.`access$getLinkItems$p`(adapter).isNullOrEmpty()) return
    // Its "No data" view shows the details once the list is drawn again.
    adapter.call("setEmptyDetails", BaconReaderStrings.requestErrorNsfw)
    adapter.notifyDataSetChanged()
}

/**
 * Called before BaconReader shows a feed's error. Whether it shows it itself: a 403 with a login is
 * a private subreddit only when the subreddit isn't NSFW and Reddit isn't blocking the app.
 */
@Export
fun onFeedRefused(adapter: LinksAdapter?, error: String?): Boolean {
    if (adapter == null || error?.contains("403") != true) return false
    if (error.contains("403 Blocked")) {
        adapter.call("loadError", error)
        return true
    }
    return ifNsfw(adapter) { nsfw ->
        adapter.call("loadError", if (nsfw) BaconReaderStrings.requestErrorNsfw else PRIVATE)
    }
}

/**
 * Asks Reddit whether the feed's subreddit is NSFW and hands [then] the answer on the main thread,
 * false when Reddit doesn't say. Returns false, without asking, when the feed isn't a subreddit
 * without posts, opened with a login.
 */
private fun ifNsfw(adapter: LinksAdapter, then: (Boolean) -> Unit): Boolean {
    val context = LinksAdapter.`access$getActivity$p`(adapter)?.applicationContext ?: return false
    val key = LinksAdapter.`access$getLinksetKey$p`(adapter) ?: return false
    val subreddit = key.redditId?.takeIf { it.isPureSubreddit }?.name ?: return false
    val token = SessionManager.getToken() ?: return false
    // A search without results says nothing about the subreddit.
    if (!key.query.isNullOrEmpty()) return false
    if (!LinksAdapter.`access$getLinkItems$p`(adapter).isNullOrEmpty()) return false

    thread(name = TAG) {
        val nsfw =
            try {
                JSONObject(about(context, subreddit, token))
                    .optJSONObject("data")
                    ?.optBoolean("over18") == true
            } catch (exception: Exception) {
                Log.i(TAG, "Reddit didn't say whether r/$subreddit is NSFW", exception)
                false
            }
        Handler(Looper.getMainLooper()).post { then(nsfw) }
    }
    return true
}

/** The subreddit's about, through the app's own request code, which refreshes the login. */
private fun about(context: Context, subreddit: String, token: SessionToken): String {
    val httpRequest =
        RedditApi::class
            .java
            .getDeclaredMethod(
                "httpRequest",
                Context::class.java,
                RequestMethod::class.java,
                String::class.java,
                Map::class.java,
                SessionToken::class.java,
            )
    httpRequest.isAccessible = true
    val path = "r/$subreddit/about"
    return httpRequest.invoke(
        null,
        context,
        RequestMethod.GET,
        path,
        HashMap<String, String>(),
        token,
    ) as String
}

private fun LinksAdapter.call(method: String, text: String) {
    try {
        val declared = javaClass.getDeclaredMethod(method, String::class.java)
        declared.isAccessible = true
        declared.invoke(this, text)
    } catch (exception: ReflectiveOperationException) {
        Log.w(TAG, "Could not call $method", exception)
    }
}
