// SPDX-FileCopyrightText: 2026 JoanComasFdz
// SPDX-License-Identifier: GPL-3.0-only

@file:JvmName("SaveRedgifsVideos")

package com.joancomasfdz.baconreader.redgifssave

import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.widget.Toast
import androidx.documentfile.provider.DocumentFile
import app.reseam.runtime.Export
import com.joancomasfdz.baconreader.common.ErrorDialog
import com.joancomasfdz.baconreader.settings.BaconReaderStrings
import com.onelouder.baconreader.imageutils.ImageHelper
import com.onelouder.baconreader.media.gfycat.RedgifHandler
import com.onelouder.baconreader.reddit.Link
import java.util.Locale
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/*
 * BaconReader saves only the Gfycat videos it once knew: every check of "Save to device" matches
 * gfycat.com, so a RedGIFs post offers no "Save to Device" and its video is never downloaded. The
 * checks also take a RedGIFs video's page, the app looks its video up with the RedGIFs API as when
 * it plays it, and the HD video is saved under RedGIFs' own name.
 */

private const val TAG = "SaveRedgifsVideos"
private const val LOOKUP_SECONDS = 60L

/** Whether the URL is a RedGIFs video's page, redgifs.com/watch/<name>: not an image's file. */
private fun isVideoPage(url: String?): Boolean {
    if (url == null || !RedgifHandler.isRedgif(url)) return false
    val name = Uri.parse(url).lastPathSegment ?: return false
    return !name.contains('.')
}

/** Whether a link offers "Save" in BaconReader's browser and its post's bar. */
@Export fun canSaveToDevice(canSave: Boolean, url: String?): Boolean = canSave || isVideoPage(url)

/** Whether a post offers "Save to Device" when its "Save" asks where to save it. */
@Export
fun canSaveOnDevice(canSave: Boolean, link: Link?): Boolean =
    canSave || (link != null && link.is_self != true && isVideoPage(link.url))

/** Whether the save service downloads the post as a video. */
@Export fun isVideo(isVideo: Boolean, link: Link?): Boolean = isVideo || isVideoPage(link?.url)

/**
 * RedGIFs' own name of the post's video, such as "pinkresponsiblegodwit.mp4", or null for others.
 */
@Export
fun fileName(link: Link?): String? {
    val url = link?.url
    if (!isVideoPage(url)) return null
    return Uri.parse(url).lastPathSegment!!.lowercase(Locale.ROOT) + ".mp4"
}

/**
 * Looks the RedGIFs video up before the save service does, on its thread, and waits for the answer.
 * The app answers on the main thread, where the service would then download it and Android refuses
 * it; the answer it keeps makes the service's own lookup answer at once, on its thread. True when
 * the URL isn't a RedGIFs video or it was found. Otherwise the empty file is removed, the reason
 * shown, and false returned: the service then reports that the content can't be downloaded.
 */
@Export
fun lookUp(context: Context?, url: String?, file: DocumentFile?): Boolean {
    if (context == null || !isVideoPage(url)) return true
    val failure =
        try {
            lookUpFailure(context, url!!)
        } catch (exception: Exception) {
            ErrorDialog.report(TAG, "Could not look the RedGIFs video up to save it", exception)
            BaconReaderStrings.saveRedgifsVideosFailed
        } ?: return true

    Log.i(TAG, "Not saved: $failure")
    try {
        file?.delete()
    } catch (exception: Exception) {
        Log.w(TAG, "Could not remove the empty file", exception)
    }
    Handler(Looper.getMainLooper()).post {
        Toast.makeText(context.applicationContext, failure, Toast.LENGTH_LONG).show()
    }
    return false
}

/** Null when the app's lookup found the video, or why it didn't. */
private fun lookUpFailure(context: Context, url: String): String? {
    val answered = CountDownLatch(1)
    var failure: String? = BaconReaderStrings.saveRedgifsVideosFailed
    val listener =
        object : ImageHelper.ImageHelperListener() {
            override fun onCancel(message: String?) {
                // "Improve post media loading" cancels with why: the video was deleted or not
                // found.
                if (
                    message == BaconReaderStrings.postMediaRedgifsDeleted ||
                        message == BaconReaderStrings.postMediaRedgifsNotFound
                ) {
                    failure = message
                }
                answered.countDown()
            }

            override fun onResolved(resolved: ImageHelper.ResolvedUrl?) {
                // Without the video, the app falls back to RedGIFs' web page.
                if (resolved?.type == ImageHelper.ContentType.VIDEO && resolved.url != null) {
                    failure = null
                }
                answered.countDown()
            }
        }
    if (!ImageHelper.resolve(context, url, null, listener)) return failure
    if (!answered.await(LOOKUP_SECONDS, TimeUnit.SECONDS)) {
        Log.w(TAG, "RedGIFs didn't answer within $LOOKUP_SECONDS s")
    }
    return failure
}
