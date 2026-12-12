package com.dynobyte.mindscroll.decide

import java.net.URI
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.Locale

enum class RecommendationType(val wireName: String) {
    NONE("none"),
    MAPS("maps"),
    YOUTUBE("youtube");

    companion object {
        fun fromWire(raw: String?): RecommendationType? {
            val normalized = raw?.trim()?.lowercase(Locale.ROOT) ?: return null
            return entries.firstOrNull { it.wireName == normalized }
        }
    }
}

data class Recommendation(
    val message: String,
    val activity: String,
    val durationMin: Int,
    val topic: String,
    val type: RecommendationType,
    val actionQuery: String? = null,
    val url: String? = null,
    val isFallback: Boolean = false
)

data class SessionReelSample(
    val topic: String?,
    val place: String?,
    val topPhrases: List<String>,
    val dwellMs: Long
)

data class RecommendationContext(
    val daypart: String,
    val sessionReels: Int,
    val sessionMinutes: Int,
    val samples: List<SessionReelSample> = emptyList()
)

fun daypartForHour(hour: Int): String = when (hour.coerceIn(0, 23)) {
    in 5..11 -> "morning"
    in 12..16 -> "afternoon"
    in 17..20 -> "evening"
    else -> "night"
}

/**
 * Pure-Kotlin URI, text-sanitization, and URL-builder helpers shared by LLM response
 * validation, [ActivityRecommender], [GuidanceCardController], and [ActionLauncher].
 *
 * Enforces HTTPS for web/YouTube URLs, rejects private/loopback web hosts and Instagram
 * hashtag pages, and limits app deep-links to an explicit scheme allow-list.
 */
object UrlSafety {
    private const val MAX_URL_LENGTH = 2048
    private const val MAX_LABEL_LENGTH = 80
    private const val MAX_QUERY_LENGTH = 120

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

    /** Builds a validated launch URL strictly from [type] and [rawQuery], never from raw LLM URLs. */
    fun buildActionUrl(type: RecommendationType, rawQuery: String?): String? {
        if (type == RecommendationType.NONE) return null
        val query = stripControlChars(rawQuery.orEmpty())
            .takeIf { it.isNotEmpty() }
            ?.take(MAX_QUERY_LENGTH)
            ?: return null
        val encoded = URLEncoder.encode(query, StandardCharsets.UTF_8.name())
        val built = when (type) {
            RecommendationType.MAPS -> "geo:0,0?q=$encoded"
            RecommendationType.YOUTUBE -> "https://www.youtube.com/results?search_query=$encoded"
            RecommendationType.NONE -> return null
        }
        return built.takeIf { isAllowedLaunchUri(it) }
    }

    fun isAllowedLaunchUri(rawUri: String): Boolean {
        val trimmed = normalizeWebSpaces(rawUri.trim())
        val parsed = parseSafeUri(trimmed) ?: return false
        val scheme = parsed.scheme?.lowercase(Locale.ROOT) ?: return false
        return if (scheme == "https") {
            isSafeWebUri(parsed)
        } else {
            isSafeAppUri(parsed, scheme)
        }
    }

    fun stripControlChars(raw: String): String =
        buildString(raw.length) {
            for (ch in raw) {
                when {
                    !ch.isISOControl() -> append(ch)
                    ch.isWhitespace() -> append(' ')
                }
            }
        }.trim().replace(Regex("\\s+"), " ")

    fun sanitizeLabel(rawLabel: String): String? {
        val cleaned = stripControlChars(rawLabel)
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
        val query = uri.rawQuery
        return !host.isNullOrBlank() || !path.isNullOrBlank() || !query.isNullOrBlank()
    }

    /**
     * Percent-encodes literal spaces in the path/query/fragment of `https://` URLs when
     * the authority contains no whitespace or control characters. Keeps all whitespace in
     * schemes, authorities, and non-space control characters strictly rejected.
     */
    private fun normalizeWebSpaces(raw: String): String {
        if (!raw.startsWith("https://", ignoreCase = true)) return raw
        val afterScheme = raw.substring(8)
        val sepIndex = afterScheme.indexOfFirst { it == '/' || it == '?' || it == '#' }
        val authority = if (sepIndex < 0) afterScheme else afterScheme.substring(0, sepIndex)
        if (authority.any { it.isWhitespace() || it.isISOControl() || chIsBackslash(it) }) return raw
        if (sepIndex < 0) return raw
        val suffix = afterScheme.substring(sepIndex)
        if (' ' !in suffix) return raw
        return raw.substring(0, 8) + authority + suffix.replace(" ", "%20")
    }

    private fun chIsBackslash(ch: Char): Boolean = ch == '\\'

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
