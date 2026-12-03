// SPDX-FileCopyrightText: 2026 JoanComasFdz
// SPDX-License-Identifier: GPL-3.0-only

@file:JvmName("FixOpenInBrowserAndShare")

package com.joancomasfdz.baconreader.browsermenu

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.util.Log
import android.view.MenuItem
import android.webkit.WebView
import app.reseam.runtime.Export
import com.onelouder.baconreader.utils.Utils

// Once the user has followed a link inside BaconReader's browser, "Open in Browser" and "Share" use
// the page it shows instead of the address the screen was opened with.

private const val TAG = "FixOpenInBrowserAndShare"

/**
 * Called at the start of BrowserActivity.onOptionsItemSelected, with its BrowserBase and the ids of
 * "Open in Browser" and "Share". Opens or shares the page the browser shows and returns true, once
 * the user has left the first page. Returns false to let the app handle the item: on the first
 * page, the app opens or shares the post's link, as before.
 */
@Export
fun onMenuItem(
    activity: Activity?,
    item: MenuItem?,
    browser: Any?,
    openId: Int,
    shareId: Int,
): Boolean {
    if (activity == null || item == null || browser == null) return false
    val open = item.itemId == openId
    if (!open && item.itemId != shareId) return false
    return try {
        val webView = webView(browser) ?: return false
        val url = followedPage(webView) ?: return false
        if (open) openInBrowser(activity, url) else share(activity, url, webView.title)
        true
    } catch (exception: Exception) {
        Log.i(TAG, "Could not read the browser's page", exception)
        false
    }
}

private fun webView(browser: Any): WebView? {
    val field = browser.javaClass.getDeclaredField("webView")
    field.isAccessible = true
    return field.get(browser) as WebView?
}

/**
 * The web page the browser shows, or null while it shows the first page it loaded. The first page
 * is the post's link, or the address BaconReader made of it (a Vimeo player, a resolved image): a
 * redirect before it showed replaces it in the history, so only a page the user went to is another
 * entry.
 */
private fun followedPage(webView: WebView): String? {
    val url = webView.url ?: return null
    if (!url.startsWith("http://") && !url.startsWith("https://")) return null
    val history = webView.copyBackForwardList()
    val first = if (history.size == 0) null else history.getItemAtIndex(0)
    if (first == null || url == first.url) return null
    return url
}

/**
 * BaconReader takes Reddit's links when the user has set them to open in it, and would open a
 * Reddit page in this same screen again: that one goes to the user's browser instead. Any other
 * page goes where Android sends it, to the YouTube app for a video.
 */
private fun openInBrowser(activity: Activity, url: String) {
    val uri = Uri.parse(url)
    val intent = Intent(Intent.ACTION_VIEW, uri).addCategory(Intent.CATEGORY_BROWSABLE)
    if (opensInThisApp(activity, intent)) {
        // Android picks the activity for the selector, a web address no app but a browser takes,
        // and gives it the page's address. A browser is never asked for by name, which needs no
        // <queries> in the manifest.
        intent.selector =
            Intent(Intent.ACTION_VIEW, Uri.parse(uri.scheme + "://"))
                .addCategory(Intent.CATEGORY_BROWSABLE)
    }
    try {
        activity.startActivity(intent)
    } catch (exception: ActivityNotFoundException) {
        Log.i(TAG, "No browser for $url", exception)
        Utils.openLinkInBrowser(activity, url)
    }
}

private fun opensInThisApp(activity: Activity, intent: Intent): Boolean {
    val info =
        activity.packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
            ?: return false
    return info.activityInfo?.packageName == activity.packageName
}

/**
 * As the app's "Share", with the page's title as the subject instead of the post's: it's another
 * page.
 */
private fun share(activity: Activity, url: String, title: String?) {
    val intent = Intent(Intent.ACTION_SEND).setType("text/plain")
    if (!title.isNullOrEmpty() && title != url) intent.putExtra(Intent.EXTRA_SUBJECT, title)
    intent.putExtra(Intent.EXTRA_TEXT, url)
    activity.startActivity(Intent.createChooser(intent, "Share this story"))
}
