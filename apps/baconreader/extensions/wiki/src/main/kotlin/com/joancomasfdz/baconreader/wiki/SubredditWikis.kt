// SPDX-FileCopyrightText: 2026 JoanComasFdz
// SPDX-License-Identifier: GPL-3.0-only

@file:JvmName("SubredditWikis")

package com.joancomasfdz.baconreader.wiki

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.util.TypedValue
import android.view.KeyEvent
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.WebView
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import app.reseam.runtime.Export
import com.joancomasfdz.baconreader.common.ErrorDialog
import com.joancomasfdz.baconreader.settings.BaconReaderStrings
import com.onelouder.baconreader.BrowserActivity
import com.onelouder.baconreader.LinkProcessor
import com.onelouder.baconreader.data.LinksetKey
import com.onelouder.baconreader.data.LinksetManager
import com.onelouder.baconreader.reddit.Subreddit
import java.lang.ref.WeakReference
import java.util.WeakHashMap

// A subreddit's wiki, on Reddit's website in BaconReader's own browser, which BaconReader already
// opens for links to a wiki. Reddit serves wikis to apps only with a login that has the wikiread
// scope.

private const val TAG = "SubredditWikis"
private const val WIKI_ITEM_ID = 0x00574b49
private const val FIND_ITEM_ID = 0x00574b46
private const val WIKI_ROW_TAG = "baconreader_patches_wiki"
private const val ICON = "baconreader_patches_wiki"
private const val BRIDGE = "BaconReaderWikiLinks"

/**
 * Reddit's website, where wikis are. A whole address in the code, so the e2e tests' "E2E fake
 * Reddit" moves it to the fake Reddit, as it moves the app's own.
 */
private const val SITE = "https://www.reddit.com"

/** The WebView of each open BaconReader browser, which the activity keeps in a private field. */
private val browsers = WeakHashMap<Activity, WeakReference<WebView>>()

/**
 * Sends taps on links that aren't to a wiki page, on Reddit or on the page's own site, to the
 * bridge, before Reddit's website opens them itself. Links inside Reddit's web components are found
 * through the event's composed path.
 */
private val LINK_SCRIPT =
    """
    (function () {
    if (window.baconReaderWikiLinks) return; window.baconReaderWikiLinks = true;
    document.addEventListener('click', function (event) {
      if (event.defaultPrevented || event.button !== 0 || event.metaKey || event.ctrlKey || event.shiftKey) return;
      var path = event.composedPath ? event.composedPath() : [event.target];
      for (var i = 0; i < path.length; i++) {
        var node = path[i];
        if (!node || node.tagName !== 'A' || !node.href) continue;
        var url; try { url = new URL(node.href, location.href); } catch (e) { return; }
        if (url.protocol !== 'https:' && url.protocol !== 'http:') return;
        if ((/(^|\.)reddit\.com$/i.test(url.hostname) || url.hostname === location.hostname)
            && /^\/r\/[^\/]+\/wiki(\/|$)/i.test(url.pathname)) return;
        event.preventDefault(); event.stopImmediatePropagation();
        BaconReaderWikiLinks.open(url.href);
        return;
      }
    }, true);
    })();
    """
        .trimIndent()

/**
 * Closes Reddit's "View in Reddit App" bar, which Reddit's website shows logged-in visitors at the
 * bottom of the page, over the wiki. It's a sheet component (#xpromo-bottom-sheet) whose shadow
 * root holds a fixed backdrop over the whole page and the bar's panel, with the bar's text and
 * buttons slotted in from the page. It's found by its text, through the components and slots around
 * it. Its close button, anywhere in the sheet, is tapped, so Reddit closes it and remembers.
 * Without one, or if the bar or its backdrop stays, the sheet is hidden and the page's scroll
 * unlocked. Reddit adds it after the page loads, so the page is watched for its first 30 seconds.
 */
private val APP_BAR_SCRIPT =
    """
    (function () {
    if (window.baconReaderWikiAppBar) return; window.baconReaderWikiAppBar = true;
    var TEXT = /^\s*View in Reddit App\s*$/i;
    function up(node) { return node.assignedSlot || node.parentNode || node.host; }
    function all(root, selector, found) {
      var nodes = root.querySelectorAll('*');
      for (var i = 0; i < nodes.length; i++) {
        if (nodes[i].matches(selector)) found.push(nodes[i]);
        if (nodes[i].shadowRoot) all(nodes[i].shadowRoot, selector, found);
      }
      if (root.shadowRoot) all(root.shadowRoot, selector, found);
      return found;
    }
    function texts(root, found) {
      var nodes = root.querySelectorAll('*');
      for (var i = 0; i < nodes.length; i++) {
        if (nodes[i].shadowRoot) texts(nodes[i].shadowRoot, found);
        for (var c = nodes[i].firstChild; c; c = c.nextSibling) {
          if (c.nodeType === 3 && TEXT.test(c.textContent)) found.push(nodes[i]);
        }
      }
      return found;
    }
    function visible(node) {
      for (var n = node; n && n.nodeType === 1; n = up(n)) { if (getComputedStyle(n).display === 'none') return false; }
      return node.getClientRects().length > 0;
    }
    function isClose(button) {
      var label = (button.getAttribute('aria-label') || '') + ' ' + (button.getAttribute('title') || '');
      if (/close|dismiss/i.test(label)) return true;
      if (button.textContent.trim()) return false;
      return /close/i.test(button.innerHTML);
    }
    function handle(text) {
      var node = text, hops = 0, dialog = null, sheet = null, topFixed = null, bottom = null;
      while (node && hops++ < 40) {
        if (node.nodeType === 1 && node !== document.body && node !== document.documentElement && node.tagName.toLowerCase() !== 'shreddit-app') {
          var tag = node.tagName.toLowerCase(), style = getComputedStyle(node), r = node.getBoundingClientRect();
          var name = tag + ' ' + node.id + ' ' + (typeof node.className === 'string' ? node.className : '');
          if (!dialog && tag === 'dialog') dialog = node;
          if (!sheet && /bottom-sheet|xpromo|^rpl-\S*(sheet|dialog|modal)/i.test(name)) sheet = node;
          if (style.position === 'fixed' || style.position === 'sticky') topFixed = node;
          if (r.height > 0 && r.height < innerHeight / 3 && r.bottom >= innerHeight - 4) bottom = node;
        }
        node = up(node);
      }
      var root = topFixed && topFixed.getRootNode(), drawnBy = root && root.host && root.host !== document.body ? root.host : null;
      var container = sheet || drawnBy || dialog || topFixed || bottom;
      if (!container) return;
      var buttons = all(container, 'button, [role=button]', []);
      for (var i = 0; i < buttons.length; i++) {
        if (isClose(buttons[i])) { buttons[i].click(); break; }
      }
      setTimeout(function () {
        var dimmed = topFixed && topFixed.isConnected && topFixed.getClientRects().length > 0 && visible(topFixed);
        if (!visible(text) && !dimmed && !(dialog && dialog.open)) return;
        if (dialog && dialog.open) dialog.close();
        container.style.setProperty('display', 'none', 'important');
        if (!document.querySelector('dialog[open]')) document.body.classList.remove('rpl-scroll-lock');
      }, 400);
    }
    var handled = [];
    function scan() {
      texts(document, []).forEach(function (text) {
        if (handled.indexOf(text) < 0 && visible(text)) { handled.push(text); handle(text); }
      });
    }
    var timer = setInterval(scan, 500);
    setTimeout(function () { clearInterval(timer); }, 30000);
    scan();
    })();
    """
        .trimIndent()

/** Called when the overflow menu of the post list is prepared: View Wiki, after View Sidebar. */
@Export
fun addWikiItem(menu: Menu?, linksetKey: LinksetKey?) {
    if (menu == null) return
    try {
        val item =
            menu.findItem(WIKI_ITEM_ID)
                ?: menu.add(Menu.NONE, WIKI_ITEM_ID, Menu.NONE, BaconReaderStrings.wikiView).also {
                    it.setShowAsAction(MenuItem.SHOW_AS_ACTION_NEVER)
                }
        item.isEnabled = subredditName(linksetKey) != null
    } catch (exception: Exception) {
        ErrorDialog.report(TAG, "Could not add View Wiki to the menu", exception)
    }
}

/** Called first when an item of the post list's menu is tapped. Whether it was View Wiki. */
@Export
fun onMenuItem(activity: Activity?, item: MenuItem?, linksetKey: LinksetKey?): Boolean {
    if (activity == null || item?.itemId != WIKI_ITEM_ID) return false
    try {
        subredditName(linksetKey)?.let { openWiki(activity, it) }
    } catch (exception: Exception) {
        ErrorDialog.report(TAG, "Could not open the wiki", exception)
    }
    return true
}

/**
 * The app prepares its menu again only on rotation. Called when another feed opens and when its
 * posts load, which resolves Random to its subreddit.
 */
@Export
fun refreshMenu(activity: Activity?) {
    activity?.runOnUiThread { activity.invalidateOptionsMenu() }
}

/**
 * Called when the sidebar screen shows a subreddit: Wiki, in a row under Moderators and
 * Multireddits.
 */
@Export
fun addWikiButton(multireddits: View?, subreddit: Subreddit?) {
    try {
        if (multireddits !is TextView) return
        val name = subreddit?.display_name ?: return
        val row = multireddits.parent as? ViewGroup ?: return
        val card = row.parent as? ViewGroup ?: return
        val wikiRow =
            card.findViewWithTag<View>(WIKI_ROW_TAG)
                ?: wikiRow(multireddits, card.getChildAt(card.indexOfChild(row) - 1)).also {
                    card.addView(it, card.indexOfChild(row) + 1)
                }
        wikiRow.findViewWithTag<View>(WIKI_ROW_TAG + "_button").setOnClickListener { view ->
            openWiki(view.context, name)
        }
    } catch (exception: Exception) {
        ErrorDialog.report(TAG, "Could not add Wiki to the sidebar", exception)
    }
}

/** Called when BaconReader's browser sets up its WebView, before its first page. */
@Export
@SuppressLint("JavascriptInterface", "AddJavascriptInterface")
fun setUpBrowser(view: WebView?) {
    if (view == null) return
    try {
        (view.context as? BrowserActivity)?.let { browsers[it] = WeakReference(view) }
        view.addJavascriptInterface(WikiLinks(view), BRIDGE)
    } catch (exception: Exception) {
        ErrorDialog.report(TAG, "Could not set up the browser for wikis", exception)
    }
}

/**
 * Called when a page of BaconReader's browser has loaded: on a wiki, taps on links go to the
 * bridge, Reddit's app bar is closed, and Find in page is in the menu.
 */
@Export
fun onPageFinished(view: WebView?, url: String?) {
    if (view == null) return
    updateFind(view, url)
    if (!isWikiPage(url)) return
    try {
        view.evaluateJavascript(LINK_SCRIPT, null)
        view.evaluateJavascript(APP_BAR_SCRIPT, null)
    } catch (exception: Exception) {
        ErrorDialog.report(TAG, "Could not watch the links of $url", exception)
    }
}

/**
 * Called first when a page in BaconReader's browser opens a link the WebView sees. On a wiki page,
 * a link that isn't to a wiki page opens as from a comment. Whether it was opened outside the page.
 */
@Export
fun openFromWiki(view: WebView?, url: String?): Boolean {
    try {
        if (view == null || !isWikiPage(view.url) || !isWebLink(url) || isWikiPage(url)) {
            return false
        }
        return openAsFromComment(view.context, url!!)
    } catch (exception: Exception) {
        ErrorDialog.report(TAG, "Could not open $url from the wiki", exception)
        return false
    }
}

/**
 * Called when BaconReader's browser has made its menu: Find in page, in the overflow menu, on a
 * wiki page.
 */
@Export
fun addFindItem(activity: Activity?, menu: Menu?) {
    if (activity == null || menu == null) return
    try {
        val view = browser(activity)
        val item =
            menu.findItem(FIND_ITEM_ID)
                ?: menu.add(Menu.NONE, FIND_ITEM_ID, Menu.NONE, BaconReaderStrings.wikiFind).also {
                    it.setShowAsAction(MenuItem.SHOW_AS_ACTION_NEVER)
                }
        item.isVisible = view != null && isWikiPage(view.url)
    } catch (exception: Exception) {
        ErrorDialog.report(TAG, "Could not add Find in page to the menu", exception)
    }
}

/**
 * Called first when an item of BaconReader's browser's menu is tapped. Whether it was Find in page.
 */
@Export
fun onBrowserMenuItem(activity: Activity?, item: MenuItem?): Boolean {
    if (activity == null || item?.itemId != FIND_ITEM_ID) return false
    try {
        browser(activity)?.let { WikiFindBar.of(activity, it) }?.open()
    } catch (exception: Exception) {
        ErrorDialog.report(TAG, "Could not open Find in page", exception)
    }
    return true
}

/**
 * Called first when BaconReader's browser gets a key. Whether it was Back, and it closed the find
 * bar.
 */
@Export
fun onBrowserKeyDown(activity: Activity?, keyCode: Int): Boolean {
    if (activity == null || keyCode != KeyEvent.KEYCODE_BACK) return false
    val findBar = WikiFindBar.existing(activity)
    if (findBar == null || !findBar.isOpen) return false
    try {
        findBar.close()
    } catch (exception: Exception) {
        ErrorDialog.report(TAG, "Could not close Find in page", exception)
    }
    return true
}

/**
 * Opens a link as BaconReader opens one in a comment: a Reddit link in its screen for it, another
 * site in a browser screen of its own, or in the browser or app the settings send it to, whose
 * "Open in Browser" opens that site. Whether it was opened: a Reddit page BaconReader has no screen
 * for stays in the wiki's browser.
 */
private fun openAsFromComment(context: Context, url: String): Boolean {
    val intent = LinkProcessor(context, url).intent ?: return false
    val component = intent.component
    val browser = component == null || BrowserActivity::class.java.name == component.className
    if (browser && LinkProcessor.isReddit(url)) return false
    if (context !is Activity) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    context.startActivity(intent)
    return true
}

/**
 * Find in page follows the page: in the menu only on a wiki page, and its matches found in each new
 * page.
 */
private fun updateFind(view: WebView, url: String?) {
    val activity = view.context as? BrowserActivity ?: return
    try {
        activity.invalidateOptionsMenu()
        val findBar = WikiFindBar.existing(activity) ?: return
        if (isWikiPage(url)) findBar.onPageFinished() else if (findBar.isOpen) findBar.close()
    } catch (exception: Exception) {
        ErrorDialog.report(TAG, "Could not update Find in page for $url", exception)
    }
}

private fun browser(activity: Activity): WebView? = browsers[activity]?.get()

/**
 * What the wiki's script calls, on a thread of the WebView's, for a tap on a link that isn't to a
 * wiki page.
 */
private class WikiLinks(private val view: WebView) {
    @JavascriptInterface
    fun open(url: String?) {
        view.post {
            try {
                // Any page can call this: only a wiki page's links leave its browser, as a tap on
                // them would.
                if (!isWebLink(url)) return@post
                if (
                    !isWikiPage(view.url) ||
                        isWikiPage(url) ||
                        !openAsFromComment(view.context, url!!)
                ) {
                    view.loadUrl(url!!)
                }
            } catch (exception: Exception) {
                ErrorDialog.report(TAG, "Could not open $url from the wiki", exception)
            }
        }
    }
}

private fun openWiki(context: Context, subreddit: String) {
    val wiki =
        Uri.parse(SITE)
            .buildUpon()
            .appendPath("r")
            .appendPath(subreddit)
            .appendPath("wiki")
            .appendPath("index")
            .build()
    context.startActivity(Intent(context, BrowserActivity::class.java).setData(wiki))
}

private fun isWebLink(url: String?): Boolean {
    val scheme = url?.let { Uri.parse(it).scheme } ?: return false
    return scheme.equals("https", ignoreCase = true) || scheme.equals("http", ignoreCase = true)
}

/** Whether the link is a page of a subreddit's wiki, as LinkProcessor tells wiki links apart. */
private fun isWikiPage(url: String?): Boolean {
    if (url == null) return false
    val uri = Uri.parse(url)
    val host = uri.host ?: return false
    val reddit =
        host == "reddit.com" ||
            host.endsWith(".reddit.com") ||
            host.equals(Uri.parse(SITE).host, ignoreCase = true)
    if (!reddit) return false
    val segments = uri.pathSegments
    return segments.size >= 3 && segments[0] == "r" && segments[2] == "wiki"
}

/**
 * The subreddit the post list shows, or null for a feed that isn't one, as View Sidebar finds it.
 */
private fun subredditName(linksetKey: LinksetKey?): String? {
    if (linksetKey == null) return null
    // Random resolves to its subreddit once the posts load.
    val redditId = LinksetManager.getResolvedRedditId(linksetKey) ?: return null
    if (!redditId.isPureSubreddit) return null
    val name = redditId.name ?: return null
    // The app counts Popular as a subreddit, but it has no wiki.
    return if (name.equals("popular", ignoreCase = true)) null else name
}

/** A row like the one of Moderators and Multireddits, with Wiki under Moderators. */
private fun wikiRow(multireddits: TextView, divider: View?): View {
    val context = multireddits.context
    val wrapper = LinearLayout(context)
    wrapper.orientation = LinearLayout.VERTICAL
    wrapper.tag = WIKI_ROW_TAG
    val dividerBackground = divider?.background?.constantState
    if (dividerBackground != null) {
        val line = View(context)
        line.background = dividerBackground.newDrawable()
        wrapper.addView(
            line,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                divider.layoutParams.height,
            ),
        )
    }

    val row = LinearLayout(context)
    row.orientation = LinearLayout.HORIZONTAL
    val wiki = Button(context)
    wiki.tag = WIKI_ROW_TAG + "_button"
    wiki.text = BaconReaderStrings.wikiButton
    wiki.setTextColor(multireddits.textColors)
    wiki.setTextSize(TypedValue.COMPLEX_UNIT_PX, multireddits.textSize)
    wiki.typeface = multireddits.typeface
    wiki.gravity = multireddits.gravity
    wiki.minHeight = multireddits.minHeight
    wiki.minimumHeight = multireddits.minimumHeight
    multireddits.background?.constantState?.let { wiki.background = it.newDrawable() }
    wiki.setPadding(
        multireddits.paddingLeft,
        multireddits.paddingTop,
        multireddits.paddingRight,
        multireddits.paddingBottom,
    )
    wiki.compoundDrawablePadding = multireddits.compoundDrawablePadding
    val icon = context.resources.getIdentifier(ICON, "drawable", context.packageName)
    if (icon != 0) {
        context.getDrawable(icon)?.mutate()?.let { drawable ->
            drawable.setTint(if (isDark(context)) Color.WHITE else 0xFF757575.toInt())
            wiki.setCompoundDrawablesWithIntrinsicBounds(drawable, null, null, null)
        }
    }
    row.addView(wiki, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
    row.addView(View(context), LinearLayout.LayoutParams(0, 0, 1f))
    wrapper.addView(
        row,
        LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT,
        ),
    )
    return wrapper
}

/** Whether BaconReader's theme is a dark one, whose icons are white. */
private fun isDark(context: Context): Boolean {
    val value = TypedValue()
    if (
        !context.theme.resolveAttribute(android.R.attr.colorBackground, value, true) ||
            value.type < TypedValue.TYPE_FIRST_COLOR_INT ||
            value.type > TypedValue.TYPE_LAST_COLOR_INT
    ) {
        return false
    }
    val color = value.data
    val luminance =
        (0.299 * Color.red(color) + 0.587 * Color.green(color) + 0.114 * Color.blue(color)) / 255
    return luminance < 0.5
}
