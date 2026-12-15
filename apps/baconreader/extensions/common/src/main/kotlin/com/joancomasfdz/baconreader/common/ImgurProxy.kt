// SPDX-FileCopyrightText: 2026 JoanComasFdz
// SPDX-License-Identifier: GPL-3.0-only

package com.joancomasfdz.baconreader.common

import app.reseam.runtime.Export
import com.joancomasfdz.baconreader.settings.ImgurProxySettings
import java.net.URL
import java.net.URLConnection
import java.net.URLEncoder
import okhttp3.Request

/**
 * Fetches Imgur's images through the proxy picked in the settings, for the countries Imgur doesn't
 * serve. Only i.imgur.com's URLs change, so a URL that already goes through the proxy is left as
 * is.
 */
object ImgurProxy {
    /** DuckDuckGo's image proxy. It serves images and GIFs, but no videos or Imgur's API. */
    const val DUCKDUCKGO = "https://external-content.duckduckgo.com/iu/?u="

    private const val IMGUR_IMAGES_HOST = "i.imgur.com"

    /** The proxy's prefix, or null when Imgur is reached directly. */
    private val prefix: String?
        get() =
            when (ImgurProxySettings.imgurProxy.value) {
                "duckduckgo" -> DUCKDUCKGO
                "custom" -> ImgurProxySettings.imgurProxyCustomUrl.value.trim().ifBlank { null }
                else -> null
            }

    /**
     * [url] through the proxy when it's an Imgur image, else [url]. A prefix that ends with "="
     * takes the URL as a query parameter, encoded, so the image's own query stays in it.
     */
    fun url(url: String): String {
        val prefix = prefix ?: return url
        if (!isImgurImage(url)) return url
        return if (prefix.endsWith("=")) prefix + URLEncoder.encode(url, "UTF-8") else prefix + url
    }

    private fun isImgurImage(url: String): Boolean {
        val host =
            try {
                URL(url).host
            } catch (exception: Exception) {
                return false
            }
        return host.equals(IMGUR_IMAGES_HOST, ignoreCase = true)
    }

    /** Opens [url], through the proxy when it's an Imgur image. */
    @Export
    @JvmStatic
    fun openConnection(url: URL?): URLConnection {
        // A null URL fails as the app's own call would.
        val original = url!!.toString()
        val proxied = url(original)
        return (if (proxied == original) url else URL(proxied)).openConnection()
    }

    /** Sets the request's URL, through the proxy when it's an Imgur image. */
    @Export
    @JvmStatic
    fun requestUrl(builder: Request.Builder?, url: String?): Request.Builder =
        // Null values fail as the app's own call would.
        builder!!.url(url(url!!))
}
