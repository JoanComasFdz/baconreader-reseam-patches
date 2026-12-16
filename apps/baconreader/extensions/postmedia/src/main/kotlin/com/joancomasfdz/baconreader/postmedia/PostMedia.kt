// SPDX-FileCopyrightText: 2026 ReVanced contributors
// SPDX-FileCopyrightText: 2026 JoanComasFdz
// SPDX-License-Identifier: GPL-3.0-only

@file:JvmName("PostMedia")

package com.joancomasfdz.baconreader.postmedia

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.drawable.GradientDrawable
import android.net.ConnectivityManager
import android.net.Uri
import android.os.Looper
import android.util.Log
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewTreeObserver
import android.webkit.WebSettings
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.ViewFlipper
import app.reseam.runtime.Export
import com.davemorrissey.labs.subscaleview.SubsamplingScaleImageView
import com.joancomasfdz.baconreader.common.DownloadProgress
import com.joancomasfdz.baconreader.common.ErrorDialog
import com.joancomasfdz.baconreader.common.GlideUtils
import com.joancomasfdz.baconreader.common.ImgurProxy
import com.joancomasfdz.baconreader.settings.BaconReaderStrings
import com.joancomasfdz.baconreader.settings.PostMediaSettings
import com.onelouder.baconreader.media.VideoHandler
import com.onelouder.baconreader.reddit.Link
import com.onelouder.baconreader.reddit.RedditPreviewImage
import java.lang.ref.WeakReference
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import java.util.WeakHashMap
import java.util.concurrent.Executors
import retrofit2.Response

/*
 * While post media loads, an overlay on the media area shows a dimmed still preview (unless "Preview
 * while loading" is off), a progress bar and, once a size is known, a label ("GIF · 80.6 MB", or "12.3 / 80.6 MB"). GIFs load through the
 * app's own cache loader, which reports the download progress.
 *
 * The overlay is drawn in the ViewOverlay of the media's ViewFlipper, so it floats above whichever
 * page the app shows (an empty PhotoView while a GIF downloads) without changing the app's views.
 * Views in a ViewOverlay are not in the accessibility tree: while the overlay shows, the
 * ViewFlipper's description tells its state ("Loading media, GIF · 80.6 MB", "Media failed to
 * load"), for screen readers and tests.
 *
 * When the media fails, an "Error details" button shows above the bar: what the post is, the URLs
 * BaconReader loaded and the errors of the loaders that failed, to report.
 */

private const val TAG = "PostMedia"

private const val PAGE_LOADING = 0
private const val PAGE_VIDEO = 3

/** The Glide target that loads an image into the app's view for long images. */
private const val LARGE_IMAGE_TARGET = "com.onelouder.baconreader.PostMediaHandler$3"

// ExoPlayer's Player.STATE_READY.
private const val PLAYER_READY = 3

private const val HTTP_NOT_FOUND = 404
private const val HTTP_GONE = 410

/** One overlay per PostMediaHandler. */
private val overlays = WeakHashMap<Any, LoadingOverlay>()

/** The HTTP status of the RedGIFs API error being reported on this thread. */
private val redgifsError = ThreadLocal<Int>()

private val sizeLookup = Executors.newFixedThreadPool(2)

/** Shows the loading overlay, at the start of PostMediaHandler.start(). */
@Export
fun onStart(
    handler: Any?,
    link: Link?,
    flipper: ViewFlipper?,
    videoHandler: VideoHandler?,
) {
    if (handler == null || flipper == null) return
    try {
        val overlay =
            overlays.getOrPut(handler) {
                LoadingOverlay(flipper, WeakReference(handler), WeakReference(videoHandler))
            }
        overlay.link = link
        overlay.show(if (PostMediaSettings.loadingPreview.value) stillPreviewUrl(link) else null)

        val gif = gifUrl(link)
        // Reddit videos (DASH) have no single file size: the bar alone shows they are loading.
        if (gif != null && link?.isRedditVideo != true) overlay.lookUpSize("GIF", gif)
    } catch (exception: Exception) {
        ErrorDialog.report(TAG, "Could not show the loading overlay", exception)
    }
}

/**
 * Whether PostMediaHandler.loadGifContent should load the URL with the app's own cache loader
 * instead of Glide: true for GIFs. The cache loader streams the file to the app's image cache and
 * reports the progress, then shows it with the app's GifImageView. Static images keep Glide.
 */
@Export fun loadsWithProgress(url: String?): Boolean = isGifUrl(url)

/** Keeps Glide's error when it could not load an image or GIF: the app then tries OkHttp. */
@Export
fun onGlideFailed(handler: Any?, url: String?, error: Throwable?) {
    val overlay = handler?.let { overlays[it] } ?: return
    overlay.flipper.post { overlay.details.add("Image load (Glide)", url, error) }
}

/**
 * Shows the loading bar as failed where the app gives up loading an image or GIF: the OkHttp
 * download that follows a failed Glide load. The app only logs it and keeps the loading page.
 */
@Export
fun onImageLoadFailed(handler: Any?, url: String?, error: Throwable?) {
    val overlay = handler?.let { overlays[it] } ?: return
    overlay.flipper.post { overlay.fail("Image download (OkHttp)", url, error) }
}

/** The answer of the OkHttp download: the bar shows the failure when it is an error. */
@Export
fun onImageResponse(handler: Any?, url: String?, response: okhttp3.Response?) {
    if (response == null || response.isSuccessful) return
    val overlay = handler?.let { overlays[it] } ?: return
    val answer = "HTTP ${response.code} ${response.message}".trim()
    val requested = response.request.url.toString()
    overlay.flipper.post {
        // The URL answered, after redirects, when it is not the one asked for.
        val where = if (requested == url) url else "$url\nAnswered by: $requested"
        overlay.fail("Image download (OkHttp)", where, answer = answer)
    }
}

/** The OkHttp download arrived, but Android could not make an image of it. */
@Export
fun onImageUnreadable(handler: Any?, url: String?) {
    val overlay = handler?.let { overlays[it] } ?: return
    overlay.flipper.post {
        overlay.fail("Image download (OkHttp)", url, answer = "Not an image Android can read")
    }
}

/**
 * The URL the app plays a Reddit video by, at the end of RedditVideo.getUrl(): its DASH playlist,
 * "&amp;" unescaped, else the app's own choice (its HLS playlist). Reddit now encodes new videos
 * only as CMAF files with a DASH playlist: the HLS playlist their post still names answers 403.
 */
@Export
fun redditVideoUrl(dashUrl: String?, appUrl: String?): String? =
    if (dashUrl.isNullOrEmpty()) appUrl else unescape(dashUrl)

/**
 * Whether a Reddit video's DASH playlist goes to the video player at once, at the start of
 * PostMediaHandler.loadToCache. BaconReader sends a video's HLS playlist to the player, but
 * downloads a DASH one first, and shows the post's web page when that fails. Like the HLS one, the
 * DASH playlist goes to the loader's listener as resolved, with the type BaconReader gives DASH:
 * the player plays it, and a failure shows on the bar and in the details.
 */
@Export
fun playsDashPlaylist(handler: Any?, url: String?): Boolean {
    if (handler == null || url == null) return false
    val link = overlays[handler]?.link ?: return false
    if (!link.isRedditVideo || !isDashPlaylist(url)) return false
    return try {
        val listener =
            handler.javaClass
                .getDeclaredField("cacheListener")
                .apply { isAccessible = true }
                .get(handler) ?: return false
        listener.javaClass
            .getMethod(
                "onResolved",
                String::class.java,
                String::class.java,
                android.graphics.Bitmap::class.java,
            )
            .invoke(listener, url, DASH_CONTENT_TYPE, null)
        true
    } catch (exception: Exception) {
        Log.i(TAG, "Could not play the DASH playlist $url", exception)
        false
    }
}

/** The content type BaconReader's image cache gives a DASH playlist. */
private const val DASH_CONTENT_TYPE = "application/dash xml"

private fun isDashPlaylist(url: String): Boolean =
    url.replaceFirst(Regex("[?#].*$"), "").lowercase(Locale.ROOT).endsWith(".mpd")

/** Remembers the URL the app's video player plays, for the details. */
@Export
fun onPlayVideo(handler: Any?, url: String?) {
    val overlay = handler?.let { overlays[it] } ?: return
    overlay.videoUrl = url
}

/**
 * Called at the start of Glide's CustomTarget.onLoadFailed. With "elongated image support", the app
 * loads images into its view for long images, whose Glide target has no failure handler: the bar
 * shows the failure.
 */
@Export
fun onLargeImageFailed(target: Any?) {
    if (target == null || target.javaClass.name != LARGE_IMAGE_TARGET) return
    try {
        val field = target.javaClass.getDeclaredField("this$0")
        field.isAccessible = true
        val overlay = field.get(target)?.let { overlays[it] } ?: return
        val url = overlay.resolvedUrl()
        overlay.flipper.post { overlay.fail("Long image load (Glide)", url) }
        // Glide's target is told no error: what the server answers when asked again tells why.
        if (url != null) {
            sizeLookup.execute {
                val check = checkAgain(url)
                overlay.flipper.post {
                    overlay.details.add("Checked again", url, check.error, check.answer)
                }
            }
        }
    } catch (exception: Exception) {
        Log.i(TAG, "Could not tell the image failed", exception)
    }
}

/** The download progress of the app's cache loader. */
@Export
fun onProgress(handler: Any?, received: Int, total: Int) {
    if (handler == null) return
    val update = Runnable { overlays[handler]?.setProgress(received, total) }
    if (Looper.myLooper() == Looper.getMainLooper()) {
        update.run()
    } else {
        overlays[handler]?.flipper?.post(update)
    }
}

/** Remembers the error of the RedGIFs API, right before BaconReader cancels the request. */
@Export
fun onRedgifsError(response: Response<*>?) {
    if (response == null) return
    redgifsError.set(response.code())
}

/**
 * The message to show when BaconReader cancels loading a RedGIFs video, or null to let the app
 * continue. For a deleted or missing video, the app would show RedGIFs' web page, which doesn't
 * work without JavaScript.
 */
@Export
fun redgifsErrorMessage(): String? {
    val code = redgifsError.get() ?: return null
    redgifsError.remove()
    return when (code) {
        HTTP_GONE -> BaconReaderStrings.postMediaRedgifsDeleted
        HTTP_NOT_FOUND -> BaconReaderStrings.postMediaRedgifsNotFound
        else -> null
    }
}

/** Whether the URL's path ends in .gif: i.redd.it/x.gif, preview.redd.it/x.gif?s=... */
private fun isGifUrl(url: String?): Boolean {
    if (url == null) return false
    return unescape(url)!!
        .lowercase(Locale.ROOT)
        .replaceFirst(Regex("[?#].*$"), "")
        .endsWith(".gif")
}

/** The GIF the app downloads for GIF posts: link.preview.images[0].variants.gif.source.url. */
private fun gifUrl(link: Link?): String? =
    unescape(firstPreviewImage(link)?.variants?.gif?.source?.url)

/** A static image of the post: the largest preview resolution, else the source. */
private fun stillPreviewUrl(link: Link?): String? {
    val image = firstPreviewImage(link) ?: return null
    val best = image.resolutions?.lastOrNull() ?: image.source
    return unescape(best?.url)
}

private fun firstPreviewImage(link: Link?): RedditPreviewImage? =
    link?.preview?.images?.firstOrNull()

/** The post and the URLs of its media, a line each, for the details of a failure. */
private fun mediaText(link: Link?, resolvedUrl: String?, videoUrl: String?): String = buildString {
    fun line(name: String, value: String?) {
        if (!value.isNullOrEmpty()) append(name).append(": ").append(value).append('\n')
    }
    line(
        "Post",
        link?.permalink?.let { if (it.startsWith("/")) "https://www.reddit.com$it" else it },
    )
    line("Title", link?.title)
    line("Link", link?.url)
    line("Domain", link?.domain)
    line("Loaded", resolvedUrl)
    line("Video", videoUrl)
    val video = link?.media?.redditVideo
    line("Reddit video DASH", video?.dashUrl)
    line("Reddit video HLS", video?.hlsUrl)
    line("Reddit video fallback", video?.fallbackUrl)
    line("Reddit video status", video?.transcodingStatus)
    line("GIF", gifUrl(link))
    line("Preview", stillPreviewUrl(link))
}

/**
 * The still preview, label and progress bar, drawn above the media's ViewFlipper. It stays until
 * the page the app shows has content: an image in the photo or GIF view, a playing video, or any
 * other page (web, blocked, error).
 */
private class LoadingOverlay(
    val flipper: ViewFlipper,
    private val handler: WeakReference<Any>,
    private val videoHandler: WeakReference<VideoHandler?>,
) {
    private val root = FrameLayout(flipper.context)
    private val still = ImageView(flipper.context)
    private val label = TextView(flipper.context)
    private val progress =
        ProgressBar(flipper.context, null, android.R.attr.progressBarStyleHorizontal)
    private val accent = accentColor(flipper.context)
    private var attached = false
    private var progressKnown = false
    private var failed = false

    /** The post whose media this is. */
    var link: Link? = null

    /** The URL the video player plays, for a video. */
    var videoUrl: String? = null

    val details = FailureDetails()
    private val detailsButton = detailsButton(flipper.context, accent, ::detailsText)

    /** The ViewFlipper's own description, given back when the overlay hides. */
    private var flipperDescription: CharSequence? = null

    /** Changes on every [show], so a late size lookup for a previous post is ignored. */
    private var generation = Any()

    private val watcher = ViewTreeObserver.OnPreDrawListener {
        if (attached && contentShown()) hide()
        true
    }

    /**
     * Video frames on a SurfaceView don't trigger pre-draw, so this also checks twice a second. A
     * video that fails (no connection, removed) stays on the video page: the bar then stops and
     * turns red. The checks go on, so the overlay still hides if the video plays later.
     */
    private val ticker =
        object : Runnable {
            override fun run() {
                if (!attached) return
                if (contentShown()) {
                    hide()
                    return
                }
                val playerError = playerError()
                when {
                    playerError != null -> fail("Video player (ExoPlayer)", videoUrl, playerError)
                    offline() -> fail("No connection", null)
                }
                flipper.postDelayed(this, TICK_MS)
            }
        }

    private val resizer = View.OnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> layout() }

    init {
        val context = flipper.context
        still.scaleType = ImageView.ScaleType.FIT_CENTER
        still.alpha = 0.45f
        root.addView(
            still,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            ),
        )

        val bottom = LinearLayout(context)
        bottom.orientation = LinearLayout.VERTICAL
        label.setTextColor(0xFFFFFFFF.toInt())
        label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
        val horizontal = dp(context, 8)
        val vertical = dp(context, 3)
        label.setPadding(horizontal, vertical, horizontal, vertical)
        label.background =
            GradientDrawable().apply {
                setColor(0x99000000.toInt())
                cornerRadius = dp(context, 10).toFloat()
            }
        bottom.addView(
            label,
            LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                )
                .apply { setMargins(dp(context, 8), 0, 0, dp(context, 6)) },
        )

        progress.max = MAX
        progress.progressTintList = ColorStateList.valueOf(accent)
        progress.indeterminateTintList = ColorStateList.valueOf(accent)
        progress.progressBackgroundTintList = ColorStateList.valueOf(0x33FFFFFF)
        bottom.addView(
            progress,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(context, 4)),
        )
        root.addView(
            bottom,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM,
            ),
        )
    }

    fun show(stillUrl: String?) {
        generation = Any()
        progressKnown = false
        failed = false
        videoUrl = null
        details.clear()
        removeDetailsButton()
        DownloadProgress.showLoading(progress, accent)
        // The bar shows it is loading; the label only appears with a size.
        setLabel(null)

        GlideUtils.clear(still)
        still.setImageDrawable(null)
        if (!attached) {
            // Another overlay of the same ViewFlipper may have described it: that isn't its own.
            flipperDescription = flipper.contentDescription?.takeUnless(::isLoadingDescription)
            flipper.overlay.add(root)
            flipper.addOnLayoutChangeListener(resizer)
            flipper.viewTreeObserver.addOnPreDrawListener(watcher)
            attached = true
        }
        layout()
        flipper.removeCallbacks(ticker)
        flipper.postDelayed(ticker, TICK_MS)
        if (stillUrl != null) {
            try {
                GlideUtils.load(still, stillUrl, null, null)
            } catch (exception: Exception) {
                Log.i(TAG, "Could not load the still preview", exception)
            }
        }
    }

    private fun hide() {
        if (!attached) return
        attached = false
        flipper.removeCallbacks(ticker)
        flipper.overlay.remove(root)
        removeDetailsButton()
        if (isLoadingDescription(flipper.contentDescription)) {
            flipper.contentDescription = flipperDescription
        }
        flipper.removeOnLayoutChangeListener(resizer)
        if (flipper.viewTreeObserver.isAlive) {
            flipper.viewTreeObserver.removeOnPreDrawListener(watcher)
        }
        GlideUtils.clear(still)
    }

    /** The real progress, for media the app loads through its own cache loader. */
    fun setProgress(received: Int, total: Int) {
        if (!attached || failed) return
        if (total > 0) {
            progressKnown = true
            progress.isIndeterminate = false
            progress.progress = (MAX.toLong() * received / total).toInt()
        }
        setLabel(progressLabel(received.toLong(), total.toLong()))
    }

    /** Shows the size label, or hides it when there is nothing to show. */
    private fun setLabel(text: String?) {
        label.text = text
        label.visibility = if (text.isNullOrEmpty()) View.GONE else View.VISIBLE
        flipper.contentDescription =
            when {
                failed -> BaconReaderStrings.postMediaLoadingFailed
                text.isNullOrEmpty() -> BaconReaderStrings.postMediaLoading
                else -> "${BaconReaderStrings.postMediaLoading}, $text"
            }
        // Views in a ViewOverlay are not measured again when their text changes.
        layout()
    }

    /** Shows "GIF · 80.6 MB" while loading, with the size the server tells for a HEAD request. */
    fun lookUpSize(kind: String, url: String) {
        val requested = generation
        sizeLookup.execute {
            val size = contentLength(url)
            if (size <= 0) return@execute
            flipper.post {
                if (attached && generation === requested && !progressKnown && !failed) {
                    setLabel(sizeLabel(kind, size))
                }
            }
        }
    }

    private fun contentShown(): Boolean {
        if (flipper.visibility != View.VISIBLE) return false
        val current = flipper.currentView
        return when (flipper.displayedChild) {
            PAGE_LOADING -> false
            PAGE_VIDEO -> playerReady()
            else -> {
                // The view for long images, which the app shows before Glide loads its image.
                val largeImage = (current as? ViewGroup)?.let(::largeImageView)
                when {
                    largeImage != null -> largeImage.hasImage()
                    // Web page, blocked, error, galleries: nothing to wait for.
                    else -> current !is ImageView || current.drawable != null
                }
            }
        }
    }

    private fun largeImageView(page: ViewGroup): SubsamplingScaleImageView? =
        (0 until page.childCount).firstNotNullOfOrNull {
            page.getChildAt(it) as? SubsamplingScaleImageView
        }

    /** Whether the app's video player has a frame ready, for videos the app starts itself. */
    private fun playerReady(): Boolean =
        try {
            val player = videoHandler.get()?.player
            player != null && player.playbackState == PLAYER_READY
        } catch (throwable: Throwable) {
            // Never leave the overlay stuck on top of a video.
            true
        }

    /**
     * The media could not be loaded: the bar stops and turns red, and the details button shows.
     * [step], [url], [error] and [answer] say what failed, for the details.
     */
    fun fail(step: String, url: String?, error: Throwable? = null, answer: String? = null) {
        if (!attached) return
        details.add(step, url, error, answer)
        if (failed) return
        failed = true
        DownloadProgress.showFailed(progress)
        setLabel(null)
        showDetailsButton()
    }

    /**
     * The button is a child of the ViewFlipper, after its pages, so that it gets the taps: views in
     * its ViewOverlay don't. The app shows its pages by index, so one more child changes none, and
     * showing a page hides it.
     */
    private fun showDetailsButton() {
        if (detailsButton.parent != null) return
        val context = flipper.context
        flipper.addView(
            detailsButton,
            FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL,
                )
                .apply { bottomMargin = dp(context, 16) },
        )
        // ViewFlipper hides every child it adds but its first.
        detailsButton.visibility = View.VISIBLE
    }

    private fun removeDetailsButton() {
        (detailsButton.parent as? ViewGroup)?.removeView(detailsButton)
    }

    /** The post, the URLs BaconReader loaded for it, and what failed. */
    private fun detailsText(): String =
        details.text(flipper.context, mediaText(link, resolvedUrl(), videoUrl))

    /** The URL the app resolved the post's link to, which it loads. */
    fun resolvedUrl(): String? =
        try {
            val owner = handler.get() ?: return null
            val field = owner.javaClass.getDeclaredField("resolvedUrl")
            field.isAccessible = true
            field.get(owner) as String?
        } catch (exception: Exception) {
            null
        }

    /** Without a connection, the app's loaders give up without telling: link resolving, images. */
    @Suppress("DEPRECATION")
    private fun offline(): Boolean =
        try {
            val connectivity =
                flipper.context.getSystemService(Context.CONNECTIVITY_SERVICE)
                    as ConnectivityManager?
            val network = connectivity?.activeNetworkInfo
            network == null || !network.isConnected
        } catch (throwable: Throwable) {
            false
        }

    /** The error the app's video player stopped with, or null. */
    private fun playerError(): Throwable? =
        try {
            if (flipper.displayedChild == PAGE_VIDEO) videoHandler.get()?.player?.playerError
            else null
        } catch (throwable: Throwable) {
            null
        }

    private fun layout() {
        val width = flipper.width
        val height = flipper.height
        root.measure(
            View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY),
        )
        root.layout(0, 0, width, height)
    }

    companion object {
        private const val MAX = 1000
        private const val TICK_MS = 500L
    }
}

/** Whether a ViewFlipper's description is one a loading overlay gave it. */
private fun isLoadingDescription(description: CharSequence?): Boolean =
    description != null &&
        (description.startsWith(BaconReaderStrings.postMediaLoading) ||
            description.toString() == BaconReaderStrings.postMediaLoadingFailed)

/** "12.3 / 84.5 MB", or "12.3 MB" when the total size is unknown. */
private fun progressLabel(received: Long, total: Long): String =
    if (total > 0) {
        DownloadProgress.progressLabel(received, total)
    } else {
        String.format(Locale.US, "%.1f MB", received / (1024.0 * 1024))
    }

/** "GIF · 80.6 MB". */
private fun sizeLabel(kind: String, bytes: Long): String =
    String.format(Locale.US, "%s · %.1f MB", kind, bytes / (1024.0 * 1024))

/** The size the server tells for a URL, or -1. Blocks. */
private fun contentLength(url: String): Long {
    var connection: HttpURLConnection? = null
    return try {
        connection = URL(ImgurProxy.url(url)).openConnection() as HttpURLConnection
        connection.requestMethod = "HEAD"
        connection.connectTimeout = 10000
        connection.readTimeout = 10000
        if (connection.responseCode == 200) connection.contentLength.toLong() else -1
    } catch (exception: Exception) {
        -1
    } finally {
        connection?.disconnect()
    }
}

private fun accentColor(context: Context): Int {
    val array = context.theme.obtainStyledAttributes(intArrayOf(android.R.attr.colorAccent))
    try {
        return array.getColor(0, 0xFF4F7EC4.toInt())
    } finally {
        array.recycle()
    }
}

private fun unescape(url: String?): String? = url?.replace("&amp;", "&")

/**
 * Turns JavaScript on in the web view of a link post when the settings say the page runs it: all
 * sites except the blocked ones, or only the allowed ones. Replaces the app's own list of sites,
 * after the app set its default.
 */
@Export
fun applyJavascript(settings: WebSettings?, url: String?) {
    if (settings != null && needsJavascript(url)) settings.javaScriptEnabled = true
}

private fun needsJavascript(url: String?): Boolean {
    try {
        val uri = Uri.parse(url ?: return false)
        val scheme = uri.scheme
        // Like the app: anything but a web page, such as an app link, runs JavaScript.
        if (
            !"http".equals(scheme, ignoreCase = true) && !"https".equals(scheme, ignoreCase = true)
        ) {
            return true
        }
        val host = uri.host ?: return false
        if (PostMediaSettings.linkPreviewJavascript.value) {
            return !isOnSites(host, PostMediaSettings.linkPreviewJavascriptBlocked.value)
        }
        return isOnSites(host, PostMediaSettings.linkPreviewJavascriptAllowed.value)
    } catch (exception: Exception) {
        Log.i(TAG, "Could not check the site of $url", exception)
        return false
    }
}

/**
 * Whether the host is one of the sites, or a subdomain of one. Sites are separated by lines, spaces
 * or commas, and can be written as links: "https://www.example.com/page" is example.com.
 */
private fun isOnSites(host: String, sites: String): Boolean {
    val lowerHost = host.lowercase(Locale.ROOT)
    for (entry in sites.split(Regex("[\\s,]+"))) {
        val site =
            entry
                .trim()
                .lowercase(Locale.ROOT)
                .replaceFirst(Regex("^[a-z]+://"), "")
                .replaceFirst(Regex("[/?#:].*$"), "")
                .replaceFirst(Regex("^www\\."), "")
        if (site.isEmpty()) continue
        if (lowerHost == site || lowerHost.endsWith(".$site")) return true
    }
    return false
}
