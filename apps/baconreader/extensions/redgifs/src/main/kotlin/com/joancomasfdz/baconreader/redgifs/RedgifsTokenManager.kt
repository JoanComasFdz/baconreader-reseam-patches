// SPDX-FileCopyrightText: 2026 ReVanced contributors
// SPDX-FileCopyrightText: 2026 JoanComasFdz
// SPDX-License-Identifier: GPL-3.0-only

package com.joancomasfdz.baconreader.redgifs

import android.util.Log
import java.io.IOException
import okhttp3.Interceptor
import okhttp3.Request
import org.json.JSONException
import org.json.JSONObject

// Reference: https://github.com/JeffreyCA/Apollo-ImprovedCustomApi/pull/67
internal object RedgifsTokenManager {
    private const val TAG = "RedgifsFix"

    // Redgifs' tokens last 24 hours: expire after 23 to leave some breathing room.
    private const val EXPIRY_SECONDS = 23L * 60 * 60

    private const val TEMPORARY_TOKEN_URL = "https://api.redgifs.com/v2/auth/temporary"

    class RedgifsToken(val accessToken: String, private val issuedAtSeconds: Long) {
        val expiresAtSeconds: Long
            get() = issuedAtSeconds + EXPIRY_SECONDS

        val isValid: Boolean
            get() = expiresAtSeconds >= nowInSeconds()
    }

    private var token: RedgifsToken? = null

    /**
     * The cached token, or a new one when there is none, it expired, or it is [refused].
     *
     * Redgifs ties a token to the address and User-Agent it was given to, so the token is asked for
     * through [chain], the client of the requests that use it, on the same connection when it is
     * still open. Only the [refused] token is replaced: when several requests are refused at once,
     * the first gets a new token and the others reuse it.
     */
    @Synchronized
    fun getToken(
        chain: Interceptor.Chain,
        userAgent: String,
        refused: RedgifsToken?,
    ): RedgifsToken {
        val cached = token
        if (cached != null && cached !== refused && cached.isValid) return cached
        return RedgifsToken(requestToken(chain, userAgent), nowInSeconds()).also { token = it }
    }

    fun oAuthResponseBody(token: RedgifsToken): String =
        JSONObject()
            .put("access_token", token.accessToken)
            .put("expiry_time", token.expiresAtSeconds - nowInSeconds())
            .put("scope", "read")
            .put("token_type", "Bearer")
            .toString()

    private fun requestToken(chain: Interceptor.Chain, userAgent: String): String {
        val request =
            Request.Builder()
                .url(TEMPORARY_TOKEN_URL)
                .header("User-Agent", userAgent)
                .header("Accept", "application/json")
                .build()
        chain.proceed(request).use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                Log.i(TAG, "Redgifs refused a temporary token: HTTP ${response.code} $body")
                throw IOException("Redgifs refused a temporary token: HTTP ${response.code}")
            }
            try {
                val json = JSONObject(body)
                Log.d(TAG, "Redgifs gave a temporary token for ${json.optString("addr")}")
                return json.getString("token")
            } catch (exception: JSONException) {
                // Not JSON, such as a web page in place of the API's answer: the post falls back to
                // Redgifs' page.
                Log.i(TAG, "Could not parse Redgifs' temporary token", exception)
                throw IOException(exception)
            }
        }
    }

    private fun nowInSeconds() = System.currentTimeMillis() / 1000
}
