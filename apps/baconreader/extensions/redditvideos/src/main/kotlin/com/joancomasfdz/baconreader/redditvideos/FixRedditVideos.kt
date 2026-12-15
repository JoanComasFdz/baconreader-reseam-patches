// SPDX-FileCopyrightText: 2026 JoanComasFdz
// SPDX-License-Identifier: GPL-3.0-only

@file:JvmName("FixRedditVideos")

package com.joancomasfdz.baconreader.redditvideos

import app.reseam.runtime.Export

/*
 * BaconReader plays a Reddit video by its HLS playlist, the first of its URLs. Reddit now encodes
 * new videos only as CMAF files with a DASH playlist: the HLS playlist their post still names is
 * not on v.redd.it, which answers 403. Every Reddit video has a DASH playlist, which the app's
 * player plays too.
 */

/**
 * The URL the app plays for a Reddit video, at the end of RedditVideo.getUrl(): its DASH playlist,
 * with the "&amp;" Reddit sends unescaped, else the app's own choice.
 */
@Export
fun playUrl(dashUrl: String?, appUrl: String?): String? =
    if (dashUrl.isNullOrEmpty()) appUrl else dashUrl.replace("&amp;", "&")
