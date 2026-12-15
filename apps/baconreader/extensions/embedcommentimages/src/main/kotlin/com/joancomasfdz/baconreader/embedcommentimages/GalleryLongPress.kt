// SPDX-FileCopyrightText: 2026 JoanComasFdz
// SPDX-License-Identifier: GPL-3.0-only

@file:JvmName("GalleryLongPress")

package com.joancomasfdz.baconreader.embedcommentimages

import android.annotation.SuppressLint
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import app.reseam.runtime.Export
import com.github.chrisbanes.photoview.PhotoView
import com.joancomasfdz.baconreader.common.ErrorDialog
import com.joancomasfdz.baconreader.settings.EmbedCommentImagesSettings
import java.util.WeakHashMap

// The long press of BaconReader's Reddit gallery and Imgur album viewers, which offers to download
// the image or video shown ("Download this media file?").
//
// "Long press to download" off, a long press there does nothing, as on an image in a comment. On,
// the offer on an image waits until the finger lifts, and a second finger landing first cancels it:
// Android takes a finger that rests before a pinch for a long press, so a pinch to zoom offered a
// download.

private const val TAG = "GalleryLongPress"

/** The long press waiting for its finger to lift, of each gallery image. */
private val pending = WeakHashMap<View, Pending>()

/** A long press of one image, and what it does once its finger lifts. */
private class Pending {
    var listener: View.OnLongClickListener? = null
    var pressed = false

    fun track(view: View, event: MotionEvent) {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN,
            MotionEvent.ACTION_POINTER_DOWN,
            MotionEvent.ACTION_CANCEL -> pressed = false
            MotionEvent.ACTION_UP -> {
                if (!pressed) return
                pressed = false
                val now = listener ?: return
                // After the image's own handling of the lift, which takes no tap from a long press.
                view.post { now.onLongClick(view) }
            }
        }
    }
}

/**
 * Replaces View.setOnLongClickListener in RedditGalleryViewer.handleCurrentItemSaving and
 * ImgurGalleryViewer.handleCurrentItemSaving, which set it on the image (a PhotoView) or an Imgur
 * album's video surface each time the viewer shows another item.
 */
@Export
fun setOnLongClickListener(view: View?, listener: View.OnLongClickListener?) {
    if (view == null) return
    try {
        if (!EmbedCommentImagesSettings.imagesLongPressDownload.value) {
            view.setOnLongClickListener(null)
            return
        }
        // A video doesn't zoom: its long press stays as it was.
        if (view !is PhotoView) {
            view.setOnLongClickListener(listener)
            return
        }
        val press = pending.getOrPut(view) { Pending().also { watch(view, it) } }
        press.listener = listener
        view.setOnLongClickListener { pressed ->
            press.pressed = true
            pressed.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            true
        }
    } catch (throwable: Throwable) {
        ErrorDialog.report(TAG, "Could not set the gallery's long press", throwable)
        view.setOnLongClickListener(listener)
    }
}

// The image's touches still all go to its attacher, which zooms, pans and taps; the long press sees
// them first.
@SuppressLint("ClickableViewAccessibility")
private fun watch(image: PhotoView, press: Pending) {
    val attacher: View.OnTouchListener = image.attacher
    image.setOnTouchListener { view, event ->
        press.track(view, event)
        attacher.onTouch(view, event)
    }
}
