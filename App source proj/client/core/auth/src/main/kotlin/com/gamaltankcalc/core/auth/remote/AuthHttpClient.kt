package com.gamaltankcalc.core.auth.remote

import com.gamaltankcalc.core.auth.domain.AuthErrorCode
import com.gamaltankcalc.core.auth.domain.AuthResult
import com.gamaltankcalc.core.auth.domain.AuthTimeouts
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.net.SocketTimeoutException
import java.util.concurrent.TimeUnit

/**
 * Raw HTTP transport for the authentication endpoint (Section 13).
 *
 * Responsibilities are deliberately narrow: POST a JSON body over HTTPS, follow only
 * allow-listed Apps Script redirects, enforce finite timeouts, cap the response size, and
 * return the final body. Contract validation is [AuthResponseParser]'s job.
 *
 * Redirect handling: OkHttp's automatic redirect following is disabled so that every hop
 * can be validated against [AuthEndpointConfig.isAllowedRedirect]. A 302/303/307/308 to an
 * allow-listed host is re-issued with the same method and body, which is what Apps Script
 * Content Service expects.
 */
class AuthHttpClient(
    private val endpointUrl: String?,
    client: OkHttpClient = defaultClient()
) {

    private val client: OkHttpClient = client

    /**
     * Execute a POST.
     *
     * @return the response body as text on a 2xx response, otherwise a typed failure.
     *         A non-2xx response that still carries a JSON failure envelope is returned as
     *         text so the parser can read its `code` — this is intentional and matches the
     *         contract rule that HTTP status alone is not authoritative.
     */
    suspend fun post(bodyJson: String): AuthResult<String> = withContext(Dispatchers.IO) {
        val url = endpointUrl ?: return@withContext AuthResult.Failure(
            code = AuthErrorCode.MISSING_CONFIGURATION,
            diagnostic = "no_endpoint"
        )

        val httpUrl = url.toHttpUrlOrNull() ?: return@withContext AuthResult.Failure(
            code = AuthErrorCode.MISSING_CONFIGURATION,
            diagnostic = "invalid_endpoint"
        )

        var currentUrl = httpUrl
        var redirects = 0

        while (true) {
            // The FIRST hop carries the credentials as a POST. Every hop after it is a
            // GET with no body, because that is what Apps Script Content Service
            // publishes: the 302 points at a one-time `script.googleusercontent.com`
            // URL that serves the already-computed response. Re-POSTing there returns
            // 405 with an HTML page, which the app would surface as a useless
            // NETWORK_ERROR while the server had in fact succeeded.
            val request = if (redirects == 0) {
                Request.Builder()
                    .url(currentUrl)
                    .post(bodyJson.toRequestBody(JSON_MEDIA_TYPE))
                    .header("Accept", "application/json")
                    .build()
            } else {
                Request.Builder()
                    .url(currentUrl)
                    .get()
                    .header("Accept", "application/json")
                    .build()
            }

            // (url-after-redirect | error) or the terminal body, computed per hop so that
            // no `continue`/`break` is needed inside a lambda.
            val hop: Hop = try {
                client.newCall(request).execute().use { response ->
                    val location = response.header("Location")
                    if (response.isRedirect && location != null) {
                        if (redirects >= AuthTimeouts.MAX_REDIRECTS) {
                            Hop.Error(AuthErrorCode.TRANSPORT_FAILURE, "redirect_limit")
                        } else {
                            val resolved = response.request.url.resolve(location)?.toString()
                            if (resolved == null || !AuthEndpointConfig.redirectPolicy(resolved)) {
                                // Never forward credentials or tokens to an unapproved host.
                                Hop.Error(AuthErrorCode.TRANSPORT_FAILURE, "redirect_denied")
                            } else {
                                val next = resolved.toHttpUrlOrNull()
                                if (next == null) Hop.Error(AuthErrorCode.TRANSPORT_FAILURE, "redirect_invalid")
                                else Hop.Redirect(next)
                            }
                        }
                    } else {
                        val body = response.body
                        if (body == null) {
                            Hop.Error(AuthErrorCode.MALFORMED_RESPONSE, "no_body")
                        } else if (body.contentLength() > AuthTimeouts.MAX_BODY_BYTES) {
                            // Hard cap: never buffer an oversized server-controlled body.
                            Hop.Error(AuthErrorCode.MALFORMED_RESPONSE, "body_too_large")
                        } else {
                            val text = body.string()
                            if (text.length.toLong() > AuthTimeouts.MAX_BODY_BYTES) {
                                Hop.Error(AuthErrorCode.MALFORMED_RESPONSE, "body_too_large")
                            } else {
                                // Content type is advisory: the parser decides validity from the
                                // JSON itself, so an HTML body still fails there.
                                Hop.Body(text)
                            }
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: SocketTimeoutException) {
                Hop.Error(AuthErrorCode.TRANSPORT_FAILURE, "timeout")
            } catch (e: javax.net.ssl.SSLException) {
                // Certificate chain, handshake, or a proxy intercepting TLS. Named
                // separately because the fix is completely different from "no network"
                // and the generic diagnostic hides which one happened.
                Hop.Error(AuthErrorCode.TRANSPORT_FAILURE, "tls:" + e.javaClass.simpleName)
            } catch (e: java.net.UnknownHostException) {
                // DNS failed: no connectivity, captive portal, or a private DNS filter.
                Hop.Error(AuthErrorCode.TRANSPORT_FAILURE, "dns")
            } catch (e: java.net.ConnectException) {
                // TCP refused or blocked — very often an on-device firewall.
                Hop.Error(AuthErrorCode.TRANSPORT_FAILURE, "connect")
            } catch (e: IOException) {
                // Connection reset, offline radio, truncated response.
                Hop.Error(AuthErrorCode.TRANSPORT_FAILURE, "io:" + e.javaClass.simpleName)
            }

            when (hop) {
                is Hop.Body -> return@withContext AuthResult.Success(hop.text)
                is Hop.Error -> return@withContext AuthResult.Failure(
                    code = hop.code,
                    diagnostic = hop.diagnostic
                )
                is Hop.Redirect -> {
                    currentUrl = hop.url
                    redirects++
                }
            }
        }
        @Suppress("UNREACHABLE_CODE")
        AuthResult.Failure(AuthErrorCode.TRANSPORT_FAILURE)
    }

    private sealed interface Hop {
        data class Redirect(val url: okhttp3.HttpUrl) : Hop
        data class Body(val text: String) : Hop
        data class Error(val code: AuthErrorCode, val diagnostic: String) : Hop
    }

    companion object {
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

        /**
         * Base client. TLS validation is left at platform defaults — no custom
         * TrustManager and no hostname verifier is installed anywhere in this feature.
         */
        fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(AuthTimeouts.CONNECT_SECONDS, TimeUnit.SECONDS)
            .readTimeout(AuthTimeouts.READ_SECONDS, TimeUnit.SECONDS)
            .writeTimeout(AuthTimeouts.WRITE_SECONDS, TimeUnit.SECONDS)
            .callTimeout(AuthTimeouts.CALL_SECONDS, TimeUnit.SECONDS)
            // Redirects are followed manually so each hop can be allow-listed.
            .followRedirects(false)
            .followSslRedirects(false)
            .retryOnConnectionFailure(false)
            .build()
    }
}
