// SPDX-FileCopyrightText: 2026 JoanComasFdz
// SPDX-License-Identifier: GPL-3.0-only

package com.joancomasfdz.baconreader.postmedia

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.drawable.GradientDrawable
import android.net.ConnectivityManager
import android.util.Log
import android.util.TypedValue
import android.widget.TextView
import com.joancomasfdz.baconreader.common.ErrorDialog
import com.joancomasfdz.baconreader.common.ImgurProxy
import com.joancomasfdz.baconreader.settings.BaconReaderStrings
import java.net.HttpURLConnection
import java.net.URL

private const val TAG = "PostMediaFailure"

/** Enough for a failure and the retries after it; a repeating one must not grow the list. */
private const val MAX_FAILURES = 10

/** Causes of a cause: ExoPlayer and OkHttp nest them a few levels deep. */
private const val MAX_CAUSES = 8

private const val CHECK_TIMEOUT_MS = 10000

/**
 * What failed while loading a post's media, and why, in the words of the loader that failed. The
 * details button shows it in a dialog that can be copied or saved, so a failure that depends on the
 * phone, the network or the day can be reported.
 */
internal class FailureDetails {
    private val failures = ArrayList<String>()

    fun clear() = failures.clear()

    /**
     * Adds a failure: [step] what loaded, [url] what it loaded, [error] why it failed, or [answer]
     * what the server answered when there is no error. The same failure twice is kept once.
     */
    fun add(step: String, url: String?, error: Throwable? = null, answer: String? = null) {
        val text = buildString {
            append(step)
            if (url != null) append(": ").append(url)
            append('\n')
            if (answer != null) append("Answer: ").append(answer).append('\n')
            if (error != null) append(describe(error))
            if (answer == null && error == null) append("No error given\n")
        }
        if (text !in failures && failures.size < MAX_FAILURES) failures.add(text)
    }

    /** [media] is what the media is: the post and the URLs it loads, a line each. */
    fun text(context: Context, media: String): String = buildString {
        append(media)
        append("\nWhat failed:\n")
        if (failures.isEmpty()) append("Nothing told why\n")
        failures.forEachIndexed { index, failure ->
            append(index + 1).append(". ").append(failure.trimEnd().replace("\n", "\n   "))
            append('\n')
        }
        append("\nNetwork: ").append(network(context)).append('\n')
        append(ErrorDialog.environment())
    }
}

/** What the server answered when asked again for a URL: its status, or the error of the request. */
internal class CheckedAgain(val answer: String?, val error: Throwable?)

/** Asks the server for [url] again and keeps only its status. Blocks. */
internal fun checkAgain(url: String): CheckedAgain {
    var connection: HttpURLConnection? = null
    return try {
        connection = URL(ImgurProxy.url(url)).openConnection() as HttpURLConnection
        connection.connectTimeout = CHECK_TIMEOUT_MS
        connection.readTimeout = CHECK_TIMEOUT_MS
        val status = connection.responseCode
        CheckedAgain("HTTP $status ${connection.responseMessage.orEmpty()}".trim(), null)
    } catch (exception: Exception) {
        CheckedAgain(null, exception)
    } finally {
        connection?.disconnect()
    }
}

/** The error and its causes, a line each, with what ExoPlayer keeps of the request that failed. */
private fun describe(error: Throwable): String = buildString {
    var cause: Throwable? = error
    var depth = 0
    while (cause != null && depth < MAX_CAUSES) {
        append(if (depth == 0) "Error: " else "Caused by: ").append(cause.javaClass.name)
        cause.message?.let { append(": ").append(it) }
        append('\n')
        request(cause)?.let { append("Request: ").append(it).append('\n') }
        playbackErrorType(cause)?.let { append("Player error type: ").append(it).append('\n') }
        cause = cause.cause.takeIf { it !== cause }
        depth++
    }
}

/** The URL of ExoPlayer's HttpDataSourceException, which its message leaves out. */
private fun request(error: Throwable): String? =
    try {
        val dataSpec = error.javaClass.getField("dataSpec").get(error)
        dataSpec?.javaClass?.getField("uri")?.get(dataSpec)?.toString()
    } catch (exception: Exception) {
        null
    }

/** ExoPlaybackException.type, whose message is often empty. */
private fun playbackErrorType(error: Throwable): String? {
    if (error.javaClass.name != "com.google.android.exoplayer2.ExoPlaybackException") return null
    return try {
        when (val type = error.javaClass.getField("type").getInt(error)) {
            0 -> "source (loading the video)"
            1 -> "renderer (decoding the video)"
            2 -> "unexpected"
            3 -> "remote"
            4 -> "out of memory"
            5 -> "timeout"
            else -> type.toString()
        }
    } catch (exception: Exception) {
        null
    }
}

@Suppress("DEPRECATION")
private fun network(context: Context): String =
    try {
        val connectivity =
            context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager?
        val network = connectivity?.activeNetworkInfo
        when {
            network == null -> "none"
            !network.isConnected -> "${network.typeName}, not connected"
            else -> network.typeName
        }
    } catch (exception: Exception) {
        "unknown"
    }

/** The "Error details" button, shown over media that failed to load. */
internal fun detailsButton(context: Context, accent: Int, details: () -> String): TextView =
    TextView(context).apply {
        text = BaconReaderStrings.postMediaErrorDetails
        contentDescription = BaconReaderStrings.postMediaErrorDetails
        setTextColor(0xFFFFFFFF.toInt())
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
        val horizontal = dp(context, 14)
        val vertical = dp(context, 8)
        setPadding(horizontal, vertical, horizontal, vertical)
        background =
            GradientDrawable().apply {
                setColor(0xCC000000.toInt())
                setStroke(dp(context, 1), accent)
                cornerRadius = dp(context, 18).toFloat()
            }
        isClickable = true
        isFocusable = true
        setOnClickListener {
            val activity = activityOf(context)
            if (activity == null) {
                Log.i(TAG, "No screen to show the details on")
                return@setOnClickListener
            }
            ErrorDialog.showDetails(activity, BaconReaderStrings.postMediaLoadingFailed, details())
        }
    }

private fun activityOf(context: Context): Activity? {
    var current: Context? = context
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}

internal fun dp(context: Context, value: Int): Int =
    Math.round(
        TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            context.resources.displayMetrics,
        )
    )
