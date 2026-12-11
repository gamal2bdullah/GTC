package com.gamaltankcalc.core.auth.remote

import java.net.URI

/**
 * Centralised, validated endpoint configuration (Section 5.1).
 *
 * The endpoint is supplied once per build variant through `BuildConfig`
 * (`AUTH_ENDPOINT_URL`) or an explicit test override. It is never hardcoded in feature
 * code, and it is not a secret: anything embedded in an APK is extractable.
 */
object AuthEndpointConfig {

    /**
     * Hosts that an Apps Script Content Service redirect may legitimately target.
     *
     * Content Service responses are redirected to a one-time URL under
     * `script.googleusercontent.com`. Anything outside this allowlist is refused so that
     * credentials and tokens are never forwarded to an arbitrary third party.
     */
    private val PRODUCTION_REDIRECT_HOSTS = setOf(
        "script.googleusercontent.com",
        "script.google.com"
    )

    /**
     * Hosts permitted as redirect targets.
     *
     * Production always uses [PRODUCTION_REDIRECT_HOSTS]. `@Volatile` because a test may
     * replace it while the transport reads it on an IO dispatcher.
     */
    @Volatile
    var allowedRedirectHosts: Set<String> = PRODUCTION_REDIRECT_HOSTS

    /**
     * The actual predicate the transport consults for every redirect hop.
     *
     * Exists so a test can exercise the redirect MECHANICS (which HTTP method each hop
     * uses) against a local `http://` server, without weakening the production rule
     * that every hop must be HTTPS on an allow-listed host. Production never assigns
     * this; it defaults to [isAllowedRedirect].
     */
    @Volatile
    var redirectPolicy: (String) -> Boolean = { isAllowedRedirect(it) }

    /**
     * Validate a candidate endpoint URL.
     *
     * @return the normalised URL on success, or `null` when unusable.
     */
    fun validateEndpoint(rawUrl: String?): String? {
        val candidate = rawUrl?.trim().orEmpty()
        if (candidate.isEmpty()) return null

        val uri = try {
            URI(candidate)
        } catch (e: Exception) {
            return null
        }

        // HTTPS strictly; cleartext is refused even in debug.
        if (!uri.scheme.equals("https", ignoreCase = true)) return null
        if (uri.host.isNullOrBlank()) return null

        // Credentials in the URL would leak through logs and tooling.
        if (uri.userInfo != null) return null

        return candidate
    }

    /** True when [target] is an HTTPS URL on an allowed redirect host. */
    fun isAllowedRedirect(target: String): Boolean {
        val uri = try {
            URI(target)
        } catch (e: Exception) {
            return false
        }
        if (!uri.scheme.equals("https", ignoreCase = true)) return false
        val host = uri.host?.lowercase() ?: return false
        return allowedRedirectHosts.any { allowed -> host == allowed }
    }
}
