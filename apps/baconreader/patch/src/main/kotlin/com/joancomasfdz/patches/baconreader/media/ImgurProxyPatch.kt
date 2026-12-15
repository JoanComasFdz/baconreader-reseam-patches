// SPDX-FileCopyrightText: 2026 JoanComasFdz
// SPDX-License-Identifier: GPL-3.0-only

package com.joancomasfdz.patches.baconreader.media

import app.reseam.patch.MethodTarget
import app.reseam.patch.Type
import app.reseam.patch.klass
import app.reseam.patch.method
import app.reseam.patch.patch
import app.reseam.patch.point
import app.reseam.patch.redirectTo
import app.reseam.patch.settings.section
import com.joancomasfdz.baconreader.common.bindings.ImgurProxy
import com.joancomasfdz.baconreader.settings.BaconReaderStrings
import com.joancomasfdz.baconreader.settings.ImgurProxySettings
import com.joancomasfdz.patches.baconreader.core.BACONREADER
import com.joancomasfdz.patches.baconreader.core.BACONREADER_PREMIUM
import com.joancomasfdz.patches.baconreader.core.SettingsPages
import com.joancomasfdz.patches.baconreader.core.baconReaderSettings

// Imgur doesn't serve some countries, such as the UK, so BaconReader shows none of its images
// there. An image proxy, such as DuckDuckGo's, fetches them instead. The patches' own downloads
// call ImgurProxy themselves; these are BaconReader's and Glide's.
val imgurProxy =
    patch(BaconReaderStrings.patchImgurProxy) {
        description(BaconReaderStrings.patchImgurProxyDescription)
        compatibleWith(BACONREADER, BACONREADER_PREMIUM)
        settings(
            baconReaderSettings,
            section(
                SettingsPages.Images,
                BaconReaderStrings.sectionImgurProxy,
                ImgurProxySettings.imgurProxy,
                ImgurProxySettings.imgurProxyCustomUrl,
            ),
        )

        execute {
            listOf(
                    glideConnection,
                    saveConnection,
                    downloadConnection,
                    imageCacheConnection,
                    imageCacheRedirect,
                )
                .forEach { it.redirectTo(ImgurProxy.openConnection) }
            glideFailedRequest.redirectTo(ImgurProxy.requestUrl)
        }
    }

// Glide loads every image the app and the patches show.
private val glideConnection =
    klass("com.bumptech.glide.load.data.HttpUrlFetcher\$DefaultHttpUrlConnectionFactory")
        .method("build")
        .openConnection()

// "Save" in a post's menu and in the image viewer.
private val saveConnection =
    klass("com.onelouder.baconreader.imageutils.SaveImageService")
        .method("getSingleFile") { returns(Type.Boolean) }
        .openConnection()

private val downloadConnection =
    klass("com.onelouder.baconreader.imageutils.DownloadImage")
        .method("DownloadFromUrl")
        .openConnection()

private const val HTTP_WRAPPER = "com.onelouder.baconreader.imagecache.HttpWrapper"

// The app's older image cache: it opens the URL, then each redirect.
private val imageCacheConnection =
    klass(HTTP_WRAPPER)
        .method("openConnection") { params(Type.String, Type.Int, Type.Int) }
        .openConnection()

private val imageCacheRedirect = klass(HTTP_WRAPPER).method("getResponseCode").openConnection()

// When Glide can't load a post's image, the app downloads it again with OkHttp.
private val glideFailedRequest =
    klass("com.onelouder.baconreader.PostMediaHandler\$4").method("onLoadFailed").point(
        "request.url"
    ) {
        invokeVirtual {
            owner("okhttp3.Request\$Builder")
            name("url")
            params(Type.String)
        }
    }

private fun MethodTarget.openConnection() =
    point("url.openConnection") {
        invokeVirtual {
            owner("java.net.URL")
            name("openConnection")
        }
    }
