package com.dynobyte.mindscroll.decide

import java.net.URI
import java.util.Locale

enum class RecommendationType(val wireName: String) {
    YOUTUBE("youtube"),
    WEB("web"),
    APP("app");

    companion object {
        fun fromWire(raw: String?): RecommendationType? {
            val normalized = raw?.trim()?.lowercase(Locale.ROOT) ?: return null
            return entries.firstOrNull { it.wireName == normalized }
        }
    }
}

data class Recommendation(
    val url: String,
    val label: String,
    val type: RecommendationType
)

data class RecommendationContext(
    val authorFallback: String = "",
    val dwellMs: Long,
    val sessionDepth: Int,
    val daypart: Int
)

/**
 * Pure-Kotlin URI and label validation shared by LLM response parsing and [ActionLauncher].
 *
 * Enforces HTTPS for web/YouTube URLs, rejects private/loopback web hosts and Instagram
 * hashtag pages, and limits app deep-links to an explicit scheme allow-list.
 */
object UrlSafety {
    private const val MAX_URL_LENGTH = 2048
    private const val MAX_LABEL_LENGTH = 80

    val ALLOWED_APP_SCHEMES: Set<String> = setOf(
        "youtube",
        "instagram",
        "twitter",
        "maps",
        "geo",
        "spotify"
    )

    private val YOUTUBE_HOSTS: Set<String> = setOf(
        "youtube.com",
        "www.youtube.com",
        "m.youtube.com",
        "youtu.be",
        "music.youtube.com"
    )

    private val INSTAGRAM_HOSTS: Set<String> = setOf(
        "instagram.com",
        "www.instagram.com",
        "m.instagram.com"
    )

    fun validateRecommendation(
        rawUrl: String,
        rawLabel: String,
        type: RecommendationType
    ): Recommendation? {
        val label = sanitizeLabel(rawLabel) ?: return null
        val url = rawUrl.trim()
        if (!isAllowedForType(url, type)) return null
        return Recommendation(url = url, label = label, type = type)
    }

    fun isAllowedLaunchUri(rawUri: String): Boolean {
        val trimmed = rawUri.trim()
        val parsed = parseSafeUri(trimmed) ?: return false
        val scheme = parsed.scheme?.lowercase(Locale.ROOT) ?: return false
        return if (scheme == "https") {
            isSafeWebUri(parsed)
        } else {
            isSafeAppUri(parsed, scheme)
        }
    }

    fun isAllowedForType(rawUri: String, type: RecommendationType): Boolean {
        val parsed = parseSafeUri(rawUri.trim()) ?: return false
        val scheme = parsed.scheme?.lowercase(Locale.ROOT) ?: return false
        return when (type) {
            RecommendationType.YOUTUBE -> {
                if (scheme != "https") return false
                if (!isSafeWebUri(parsed)) return false
                val host = parsed.host?.lowercase(Locale.ROOT) ?: return false
                host in YOUTUBE_HOSTS
            }

            RecommendationType.WEB -> {
                scheme == "https" && isSafeWebUri(parsed)
            }

            RecommendationType.APP -> {
                isSafeAppUri(parsed, scheme)
            }
        }
    }

    fun sanitizeLabel(rawLabel: String): String? {
        val cleaned = buildString(rawLabel.length) {
            for (ch in rawLabel) {
                if (!ch.isISOControl()) append(ch)
            }
        }.trim().replace(Regex("\\s+"), " ")
        if (cleaned.isEmpty()) return null
        return cleaned.take(MAX_LABEL_LENGTH)
    }

    private fun parseSafeUri(raw: String): URI? {
        if (raw.isEmpty() || raw.length > MAX_URL_LENGTH) return null
        for (ch in raw) {
            if (ch.isWhitespace() || ch.isISOControl() || ch == '\\') return null
        }
        val uri = try {
            URI(raw)
        } catch (_: Throwable) {
            return null
        }
        if (uri.scheme.isNullOrBlank()) return null
        if (uri.rawUserInfo != null) return null
        return uri
    }

    private fun isSafeWebUri(uri: URI): Boolean {
        if (uri.isOpaque) return false
        val host = uri.host?.lowercase(Locale.ROOT)?.trimEnd('.') ?: return false
        if (host.isEmpty() || !host.contains('.')) return false
        if (host == "localhost" || host.endsWith(".localhost") || host.endsWith(".local") || host.endsWith(".internal")) {
            return false
        }
        if (isPrivateOrDisallowedIp(host)) return false
        if (uri.port != -1 && uri.port != 443) return false
        if (host in INSTAGRAM_HOSTS) {
            val path = uri.rawPath?.lowercase(Locale.ROOT).orEmpty()
            if (path.startsWith("/explore/tags/")) return false
        }
        return true
    }

    private fun isSafeAppUri(uri: URI, scheme: String): Boolean {
        if (scheme !in ALLOWED_APP_SCHEMES) return false
        if (scheme == "geo") {
            return uri.isOpaque && !uri.schemeSpecificPart.isNullOrBlank()
        }
        if (scheme == "spotify" && uri.isOpaque) {
            return !uri.schemeSpecificPart.isNullOrBlank()
        }
        if (uri.isOpaque) return false
        val host = uri.host
        val path = uri.rawPath
        return !host.isNullOrBlank() || !path.isNullOrBlank()
    }

    private fun isPrivateOrDisallowedIp(host: String): Boolean {
        val bare = host.removePrefix("[").removeSuffix("]")
        if (bare == "::1" || bare == "::" || bare.startsWith("fe80:") || bare.startsWith("fc") || bare.startsWith("fd")) {
            return true
        }
        val tld = bare.substringAfterLast('.')
        val parts = bare.split('.')
        if (parts.size == 4 && parts.all { it.all(Char::isDigit) }) {
            // Reject leading-zero octal ambiguity (e.g. 0177.0.0.1)
            if (parts.any { it.length > 1 && it.startsWith('0') }) return true
            val octets = parts.map { it.toIntOrNull() ?: return true }
            if (octets.any { it !in 0..255 }) return true
            val a = octets[0]
            val b = octets[1]
            return a == 0 ||
                a == 10 ||
                a == 127 ||
                (a == 169 && b == 254) ||
                (a == 172 && b in 16..31) ||
                (a == 192 && b == 168)
        }
        // Any non-IPv4 hostname must have an alphabetic TLD (blocks hex/octal IP variants).
        return !tld.any { it in 'a'..'z' }
    }
}
