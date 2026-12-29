package com.fedha.kjsearevision.core.common

import java.net.URI
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

/**
 * Resolves catalogue document paths safely against the configured HTTPS base URL.
 * Rejects unsafe schemes (http, file, javascript, data, content, etc.),
 * path traversal sequences, and malformed URIs.
 */
object SafeUrlResolver {

    private val FORBIDDEN_SCHEMES = setOf(
        "http", "file", "javascript", "data", "content", "ftp", "about", "blob"
    )

    fun resolvePdfUrl(baseUrl: String, rawPath: String?): String? {
        if (rawPath.isNullOrBlank()) return null
        val trimmed = rawPath.trim()

        val normalizedBase = ensureTrailingSlash(baseUrl.trim())
        val baseUri = runCatching { URI(normalizedBase) }.getOrNull() ?: return null
        if (!baseUri.scheme.equals("https", ignoreCase = true) || baseUri.host.isNullOrBlank()) {
            return null
        }

        // Check for explicit scheme on the candidate path
        val schemeMatch = Regex("^([a-zA-Z][a-zA-Z0-9+.-]*):").find(trimmed)
        if (schemeMatch != null) {
            val scheme = schemeMatch.groupValues[1].lowercase()
            if (scheme != "https" || scheme in FORBIDDEN_SCHEMES) {
                return null
            }
            val absoluteUri = parseEncodedAbsoluteHttpsUrl(trimmed) ?: return null
            if (!absoluteUri.scheme.equals("https", ignoreCase = true) || absoluteUri.host.isNullOrBlank()) {
                return null
            }
            if (hasPathTraversal(absoluteUri.rawPath)) return null
            return absoluteUri.toASCIIString()
        }

        // Reject protocol-relative URLs (e.g. //evil.com/x.pdf)
        if (trimmed.startsWith("//")) return null

        // Relative path: reject path traversal
        val relative = trimmed.removePrefix("/")
        val rawSegments = relative.split("/")
        if (rawSegments.any { it == ".." || it == "." || it.isBlank() }) return null

        val encodedPath = rawSegments.joinToString("/") { encodePathSegment(it) }
        val basePath = baseUri.rawPath.orEmpty().trimEnd('/')
        val combinedPath = if (basePath.isEmpty()) "/$encodedPath" else "$basePath/$encodedPath"

        return runCatching {
            URI("https://${baseUri.rawAuthority}$combinedPath").toASCIIString()
        }.getOrNull()
    }

    fun isSafeHttpsUrl(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        val uri = runCatching { URI(url.trim()) }.getOrNull() ?: return false
        return uri.scheme.equals("https", ignoreCase = true) && !uri.host.isNullOrBlank()
    }

    private fun parseEncodedAbsoluteHttpsUrl(raw: String): URI? {
        // First try directly if already valid
        runCatching { URI(raw) }.getOrNull()?.let { return it }
        // Otherwise percent-encode spaces/unsafe characters in the path portion
        val schemeSep = raw.indexOf("://")
        if (schemeSep == -1) return null
        val afterScheme = raw.substring(schemeSep + 3)
        val pathStart = afterScheme.indexOf('/')
        val authority = if (pathStart == -1) afterScheme else afterScheme.substring(0, pathStart)
        val pathAndRest = if (pathStart == -1) "" else afterScheme.substring(pathStart)
        val queryStart = pathAndRest.indexOf('?')
        val pathOnly = if (queryStart == -1) pathAndRest else pathAndRest.substring(0, queryStart)
        val query = if (queryStart == -1) null else pathAndRest.substring(queryStart + 1)

        val encodedPath = pathOnly.split("/").joinToString("/") { seg ->
            if (seg.isEmpty()) "" else encodePathSegment(seg)
        }
        val rawUrl = buildString {
            append("https://").append(authority).append(encodedPath)
            if (query != null) append('?').append(query)
        }
        return runCatching { URI(rawUrl) }.getOrNull()
    }

    private fun encodePathSegment(segment: String): String {
        // Avoid double-encoding valid %XX sequences
        val decoded = runCatching {
            java.net.URLDecoder.decode(segment.replace("+", "%2B"), StandardCharsets.UTF_8.name())
        }.getOrDefault(segment)
        return URLEncoder.encode(decoded, StandardCharsets.UTF_8.name())
            .replace("+", "%20")
            .replace("%28", "(")
            .replace("%29", ")")
    }

    private fun hasPathTraversal(path: String?): Boolean {
        if (path.isNullOrEmpty()) return false
        return path.split("/").any { it == ".." }
    }

    private fun ensureTrailingSlash(url: String): String {
        return if (url.endsWith("/")) url else "$url/"
    }
}
