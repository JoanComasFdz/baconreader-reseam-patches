// SPDX-FileCopyrightText: 2026 ReVanced contributors
// SPDX-FileCopyrightText: 2026 JoanComasFdz
// SPDX-License-Identifier: GPL-3.0-only

package com.joancomasfdz.patches.baconreader.comments

import app.reseam.patch.MethodTarget
import app.reseam.patch.PointTarget
import app.reseam.patch.Type
import app.reseam.patch.after
import app.reseam.patch.field
import app.reseam.patch.klass
import app.reseam.patch.method
import app.reseam.patch.patch
import app.reseam.patch.point
import app.reseam.patch.redirectTo
import app.reseam.patch.settings.gate
import app.reseam.patch.settings.section
import com.joancomasfdz.baconreader.common.bindings.BlockedComments
import com.joancomasfdz.baconreader.embedcommentimages.bindings.EmbedCommentImages
import com.joancomasfdz.baconreader.embedcommentimages.bindings.GalleryLongPress
import com.joancomasfdz.baconreader.settings.BaconReaderStrings
import com.joancomasfdz.baconreader.settings.EmbedCommentImagesSettings
import com.joancomasfdz.patches.baconreader.core.BACONREADER
import com.joancomasfdz.patches.baconreader.core.BACONREADER_PREMIUM
import com.joancomasfdz.patches.baconreader.core.SettingsPages
import com.joancomasfdz.patches.baconreader.core.baconReaderSettings
import com.joancomasfdz.patches.baconreader.core.commentBodyTouch
import com.joancomasfdz.patches.baconreader.core.postMediaText
import com.joancomasfdz.patches.baconreader.media.fixImgurApi

private const val COMMENT_HOLDER = "com.onelouder.baconreader.adapters.CommentHolder"
private const val BUFFER_TYPE = "android.widget.TextView\$BufferType"

// BaconReader shows images in comments and posts as links, and GIFs as a "GIF" link. Reddit's
// emotes show as their raw <img> tags, and videos uploaded in comments link to a Reddit page that
// doesn't play them. Imgur albums are listed with the app's Imgur client, which needs Fix Imgur
// API.
val embedCommentImages =
    patch(BaconReaderStrings.patchEmbedCommentImages) {
        description(BaconReaderStrings.patchEmbedCommentImagesDescription)
        compatibleWith(BACONREADER, BACONREADER_PREMIUM)
        dependsOn(fixImgurApi)
        settings(
            baconReaderSettings,
            section(
                SettingsPages.Images,
                BaconReaderStrings.sectionEmbedCommentImages,
                EmbedCommentImagesSettings.showImages,
                EmbedCommentImagesSettings.imagesFullWidth,
                EmbedCommentImagesSettings.imagesLongPressDownload,
                EmbedCommentImagesSettings.imagesWifiOnly,
                EmbedCommentImagesSettings.imagesTapToLoad,
                EmbedCommentImagesSettings.showVideos,
            ),
            section(
                SettingsPages.Links,
                BaconReaderStrings.sectionEmbedCommentImages,
                EmbedCommentImagesSettings.youtubeTitles,
                EmbedCommentImagesSettings.youtubeThumbnails,
                EmbedCommentImagesSettings.xPosts,
                EmbedCommentImagesSettings.blueskyPosts,
            ),
        )

        execute {
            // The views the images and videos are shown in are made in code: these ids name them, a
            // GIF's apart from an image's, the full-screen viewer, and an Imgur album and its "1 /
            // 3"
            // counter, so the e2e tests find them.
            resources.addId("baconreader_patches_comment_image")
            resources.addId("baconreader_patches_comment_gif")
            resources.addId("baconreader_patches_comment_video")
            resources.addId("baconreader_patches_image_viewer")
            resources.addId("baconreader_patches_video_full_screen")
            resources.addId("baconreader_patches_comment_album")
            resources.addId("baconreader_patches_album_counter")
            // The copies of a text that show what follows each of its media links.
            resources.addId("baconreader_patches_text_after_media")
            // The scroll of an image, GIF or video post's text, under its media.
            resources.addId("baconreader_patches_post_media_text")

            // The images are shown instead of the "GIF" link the app puts in place of the <img>.
            gate(EmbedCommentImagesSettings.showImages) { handleGifLink.alwaysReturn() }

            // Reddit's API sends the same placeholder for every emote, so the real ones are found
            // in the comment's markdown.
            commentBodyText.after {
                EmbedCommentImages.embedComment(
                    capture("textView"),
                    // "Keep replies to blocked users" shows a blocked user's comment as a
                    // placeholder: nothing of it is embedded.
                    BlockedComments.markdown(param(0), param(0).field(messageBody)),
                )
            }
            // A comment's text is cut at its bare media links too; the copies with the text after
            // each link get the comment body's touch listener.
            commentBodyTouch.captureArgumentAs("view", 0).captureArgumentAs("listener", 1).after {
                EmbedCommentImages.rememberTouch(capture("view"), capture("listener"))
            }
            // A post's text is cut at its bare media links, which its media replace, and its
            // images start at full width.
            postText.after { EmbedCommentImages.embedPostText(capture("textView")) }
            // Card mode shows the post text in a list whose rows are a TextView alone, so each
            // row is put in a column where its images go under the text.
            cardPostRow.redirectTo(EmbedCommentImages.inflateCardText)
            cardPostText.after { EmbedCommentImages.embedPostText(capture("textView")) }
            // Image, GIF and video posts show their text under the media, in a scroll that leaves
            // the media most of the height.
            postMediaText.after { EmbedCommentImages.embed(capture("textView")) }
            // A Reddit gallery's and an Imgur album's long press, which offers to download what
            // they show, follows "Long press to download", and a pinch to zoom is no long press.
            galleryLongPress.redirectTo(GalleryLongPress.setOnLongClickListener)
            albumLongPress.redirectTo(GalleryLongPress.setOnLongClickListener)
        }
    }

private val handleGifLink = klass(COMMENT_HOLDER).method("handleGifLinkInComment")

// A Reddit gallery's viewer offers to download the image it shows on a long press ("Download this
// media file?").
private val galleryLongPress =
    klass("com.onelouder.baconreader.reddit_gallery.RedditGalleryViewer")
        .method("handleCurrentItemSaving") { params(Type.String) }
        .setOnLongClickListener("galleryLongPress", "com.github.chrisbanes.photoview.PhotoView")

// An Imgur album's viewer offers to download the image or video it shows on a long press.
private val albumLongPress =
    klass("com.onelouder.baconreader.imgur_gallery.ImgurGalleryViewer")
        .method("handleCurrentItemSaving") { params("java.lang.String", "android.view.View") }
        .setOnLongClickListener("albumLongPress", "android.view.View")

/** The method's [view].setOnLongClickListener(OnLongClickListener) call. */
private fun MethodTarget.setOnLongClickListener(debugName: String, view: String): PointTarget =
    point(debugName) {
        invokeVirtual {
            owner(view)
            name("setOnLongClickListener")
            params("android.view.View\$OnLongClickListener")
        }
    }

private val messageBody = klass("com.onelouder.baconreader.reddit.Message").field("body")

// The comment's own text, set as spannable; the other setText calls set its header and footer.
private val commentBodyText =
    klass(COMMENT_HOLDER)
        .method("updateView")
        .point("commentBodyText") {
            invokeVirtual {
                owner("android.widget.TextView")
                name("setText")
                params(Type.CharSequence, BUFFER_TYPE)
            }
        }
        .captureArgumentAs("textView", 0)

private val postText =
    klass("com.onelouder.baconreader.adapters.DetailLinkFragment")
        .method("updateSelftext")
        .setText("postText", "android.widget.TextView")

private val cardPostRow =
    klass("com.onelouder.baconreader.adapters.SelftextAdapter").method("getView").point(
        "cardPostRow"
    ) {
        invokeVirtual {
            owner("android.view.LayoutInflater")
            name("inflate")
        }
    }

private val cardPostText =
    klass("com.onelouder.baconreader.adapters.SelftextAdapter")
        .method("getView")
        .setText("cardPostText", "android.widget.TextView")

/**
 * The method's TextView.setText(CharSequence) call on a [textView] class, with the view captured.
 */
private fun MethodTarget.setText(debugName: String, textView: String): PointTarget =
    point(debugName) {
            invokeVirtual {
                owner(textView)
                name("setText")
                params(Type.CharSequence)
            }
        }
        .captureArgumentAs("textView", 0)
