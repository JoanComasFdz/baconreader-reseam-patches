// SPDX-FileCopyrightText: 2026 JoanComasFdz
// SPDX-License-Identifier: GPL-3.0-only

package com.joancomasfdz.patches.baconreader.posts

import app.reseam.patch.after
import app.reseam.patch.before
import app.reseam.patch.field
import app.reseam.patch.klass
import app.reseam.patch.method
import app.reseam.patch.patch
import com.joancomasfdz.baconreader.settings.BaconReaderStrings
import com.joancomasfdz.baconreader.wiki.bindings.SubredditWikis
import com.joancomasfdz.patches.baconreader.core.BACONREADER
import com.joancomasfdz.patches.baconreader.core.BACONREADER_PREMIUM
import com.joancomasfdz.patches.baconreader.core.baconReaderSettings
import com.joancomasfdz.patches.baconreader.core.mainActivity
import com.joancomasfdz.patches.baconreader.core.mainActivityOpenLinkset
import com.joancomasfdz.patches.baconreader.core.mainActivityPrepareMenu

private const val BROWSER_ACTIVITY = "com.onelouder.baconreader.BrowserActivity"
private const val BROWSER_BASE = "com.onelouder.baconreader.BrowserBase"
private const val BROWSER_CLIENT = "$BROWSER_BASE\$BrowserClient"
private const val SIDEBAR_FRAGMENT = "com.onelouder.baconreader.SidebarFragment"

// BaconReader has no way to a subreddit's wiki. It opens links to one in its own browser, where
// Reddit's website shows wikis without a login. Reddit's API serves them only to a login with the
// wikiread scope, which BaconReader's login doesn't ask for, and Reddit refuses its pages' JSON
// without a login.
val subredditWikis =
    patch(BaconReaderStrings.patchSubredditWikis) {
        description(BaconReaderStrings.patchSubredditWikisDescription)
        compatibleWith(BACONREADER, BACONREADER_PREMIUM)
        dependsOn(baconReaderSettings)

        execute {
            // A white open book in 24 dp, which the extension tints like the icons next to it.
            resources.addFile(
                "drawable",
                "baconreader_patches_wiki",
                "res/drawable/baconreader_patches_wiki.xml",
                WIKI_ICON.toByteArray(),
            )
            // The find bar's field and its count of matches are made in code: these ids name them,
            // so the e2e tests find them.
            resources.addId("baconreader_patches_wiki_find_field")
            resources.addId("baconreader_patches_wiki_find_count")

            mainActivityPrepareMenu.before {
                SubredditWikis.addWikiItem(param(0), thisObject.field(linksetKey))
            }
            mainMenuItem.before {
                whenTrue(
                    SubredditWikis.onMenuItem(thisObject, param(0), thisObject.field(linksetKey))
                ) {
                    returnTrue()
                }
            }
            // The app prepares its menu again only on rotation: View Wiki follows the feed that
            // opens and Random's subreddit, which is known once its posts load.
            mainActivityOpenLinkset.before { SubredditWikis.refreshMenu(thisObject) }
            firstLink.before { SubredditWikis.refreshMenu(thisObject) }

            // Wiki goes under Moderators and Multireddits, once the subreddit has loaded.
            initSubreddit.before {
                SubredditWikis.addWikiButton(thisObject.field(multireddits), param(0))
            }

            // Reddit's website moves between its pages with JavaScript, which the WebView client
            // doesn't see: a script on each wiki page hands taps on links to the extension, through
            // an object the WebView gets before its first page.
            browserSetUp.after { SubredditWikis.setUpBrowser(thisObject.field(browserWebView)) }
            pageFinished.before { SubredditWikis.onPageFinished(param(0), param(1)) }
            overrideUrlLoading.before {
                whenTrue(SubredditWikis.openFromWiki(param(0), param(1))) { returnTrue() }
            }

            // Reddit's website has no search inside a page, and wiki pages are long: "Find in
            // page", in the browser's menu on a wiki page, opens a find bar under the toolbar.
            browserCreateMenu.after { SubredditWikis.addFindItem(thisObject, param(0)) }
            browserMenuItem.before {
                whenTrue(SubredditWikis.onBrowserMenuItem(thisObject, param(0))) { returnTrue() }
            }
            // Back closes the find bar before the browser goes back a page.
            browserKeyDown.before {
                whenTrue(SubredditWikis.onBrowserKeyDown(thisObject, param(0))) { returnTrue() }
            }
        }
    }

/** An open book, as an outline like the sidebar's other icons. */
private val WIKI_ICON =
    """
    <vector xmlns:android="http://schemas.android.com/apk/res/android"
        android:width="24dp"
        android:height="24dp"
        android:viewportWidth="24"
        android:viewportHeight="24">
        <path
            android:fillColor="#00000000"
            android:strokeColor="#FFFFFFFF"
            android:strokeWidth="2"
            android:strokeLineCap="round"
            android:strokeLineJoin="round"
            android:pathData="M12,6C10,4.7 7,4 3,4V18C7,18 10,18.7 12,20C14,18.7 17,18 21,18V4C17,4 14,4.7 12,6Z M12,6V20" />
    </vector>
    """
        .trimIndent()

private val linksetKey = mainActivity.field("linksetKey")

private val mainMenuItem = mainActivity.method("onOptionsItemSelected")

// Called when the posts of the feed have loaded.
private val firstLink = mainActivity.method("onFirstLink")

// Fills the sidebar screen once the subreddit's about data has loaded.
private val initSubreddit = klass(SIDEBAR_FRAGMENT).method("initSubreddit")

private val multireddits = klass(SIDEBAR_FRAGMENT).field("multireddits")

// Sets up the WebView of BaconReader's own browser.
private val browserSetUp = klass(BROWSER_BASE).method("<init>")

private val browserWebView = klass(BROWSER_BASE).field("webView")

private val pageFinished = klass(BROWSER_CLIENT).method("onPageFinished")

private val overrideUrlLoading = klass(BROWSER_CLIENT).method("shouldOverrideUrlLoading")

private val browserCreateMenu = klass(BROWSER_ACTIVITY).method("onCreateOptionsMenu")

private val browserMenuItem = klass(BROWSER_ACTIVITY).method("onOptionsItemSelected")

private val browserKeyDown = klass(BROWSER_ACTIVITY).method("onKeyDown")
