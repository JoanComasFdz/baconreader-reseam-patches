// SPDX-FileCopyrightText: 2026 ReVanced contributors
// SPDX-FileCopyrightText: 2026 JoanComasFdz
// SPDX-License-Identifier: GPL-3.0-only

package com.joancomasfdz.baconreader.redgifs

import android.util.Log
import java.net.HttpURLConnection
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody

internal object RedgifsInterceptor : Interceptor {
    private const val TAG = "RedgifsFix"

    // BaconReader sends this static user agent on Redgifs API calls.
    private const val USER_AGENT = "BaconReader"

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        if (request.url.host != "api.redgifs.com") return chain.proceed(request)

        val token = RedgifsTokenManager.getToken(chain, USER_AGENT, null)
        // BaconReader still asks the removed OAuth endpoint for its token, so it gets the
        // temporary one in the shape that endpoint used.
        if (request.url.encodedPath == "/v2/oauth/client") {
            return jsonResponse(request, RedgifsTokenManager.oAuthResponseBody(token))
        }

        val response = chain.proceed(withToken(request, token))
        val code = response.code
        if (
            code != HttpURLConnection.HTTP_UNAUTHORIZED && code != HttpURLConnection.HTTP_FORBIDDEN
        ) {
            return response
        }
        // Redgifs ties a token to the address and User-Agent it was given to: after the phone's
        // address changes, it refuses the token (401) until a new one is asked for.
        Log.i(TAG, "Redgifs refused its token: HTTP $code, asking for a new one")
        response.close()
        return chain.proceed(
            withToken(request, RedgifsTokenManager.getToken(chain, USER_AGENT, token))
        )
    }

    private fun withToken(request: Request, token: RedgifsTokenManager.RedgifsToken): Request =
        request
            .newBuilder()
            .header("Authorization", "Bearer " + token.accessToken)
            .header("User-Agent", USER_AGENT)
            .build()

    private fun jsonResponse(request: Request, body: String): Response =
        Response.Builder()
            .message("OK")
            .code(HttpURLConnection.HTTP_OK)
            .protocol(Protocol.HTTP_1_1)
            .request(request)
            .header("Content-Type", "application/json")
            .body(body.toResponseBody("application/json".toMediaType()))
            .build()
}
