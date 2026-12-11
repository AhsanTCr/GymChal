package com.example.utils

import com.example.config.AppConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

data class GitHubReleaseAsset(
    val name: String,
    val downloadUrl: String,
    val sizeBytes: Long = 0L,
    val sha256Digest: String? = null
)

data class GitHubReleaseResult(
    val tagName: String = "",
    val version: String,
    val releaseName: String = "",
    val releaseDate: String,
    val downloadUrl: String?,
    val apkAssetName: String? = null,
    val apkSizeBytes: Long = 0L,
    val sha256Digest: String? = null,
    val checksumAssetUrl: String? = null,
    val releasePageUrl: String?,
    val highlights: List<String>,
    val rawReleaseNotes: String = ""
)

sealed class GitHubReleaseFetchResult {
    data class Success(val release: GitHubReleaseResult) : GitHubReleaseFetchResult()
    data class Failure(val message: String, val httpCode: Int? = null) : GitHubReleaseFetchResult()
}

/**
 * Queries GitHub Releases REST API (`/repos/AhsanTCr/GymChal/releases/latest`, with
 * fallback to `/releases?per_page=10`) to detect the latest GymChal APK release,
 * extract actual semantic app versions even when release tags include random push
 * `+0.55..+0.85` suffixes/prefixes, and parse SHA-256 digests when published.
 */
object GitHubReleaseChecker {

    private val semanticVersionRegex = Regex("""(?<![+\d.])(\d+\.\d+\.\d+(?:\.\d+)?)""")
    private val fallbackVersionRegex = Regex("""(?<![+\d.])(\d+\.\d+)""")
    private val labeledSha256Regex = Regex("""(?i)(?:sha-?256|checksum|digest)\s*[:=\s]+\s*`?([0-9a-f]{64})`?""")
    private val standaloneSha256Regex = Regex("""\b([0-9a-fA-F]{64})\b""")

    suspend fun fetchLatestRelease(
        repoSlug: String = AppConfig.DEFAULT_GITHUB_REPO
    ): GitHubReleaseResult? {
        return when (val outcome = fetchLatestReleaseDetailed(repoSlug)) {
            is GitHubReleaseFetchResult.Success -> outcome.release
            is GitHubReleaseFetchResult.Failure -> null
        }
    }

    suspend fun fetchLatestReleaseDetailed(
        repoSlug: String = AppConfig.DEFAULT_GITHUB_REPO
    ): GitHubReleaseFetchResult = withContext(Dispatchers.IO) {
        val cleanSlug = repoSlug
            .trim()
            .removePrefix("https://github.com/")
            .trim('/')
            .ifBlank { AppConfig.GITHUB_RELEASES_REPO }
        if (!cleanSlug.contains('/')) {
            return@withContext GitHubReleaseFetchResult.Failure("Invalid GitHub repository: $cleanSlug")
        }

        val latestEndpoint = "https://api.github.com/repos/$cleanSlug/releases/latest"
        val (latestCode, latestBody) = executeGet(latestEndpoint)
        val parsedLatest = if (latestCode in 200..299 && !latestBody.isNullOrBlank()) {
            parseReleaseJson(latestBody)
        } else {
            null
        }

        val resolvedRelease = if (parsedLatest != null && parsedLatest.downloadUrl?.endsWith(".apk", ignoreCase = true) == true) {
            parsedLatest
        } else {
            val listEndpoint = "https://api.github.com/repos/$cleanSlug/releases?per_page=10"
            val (listCode, listBody) = executeGet(listEndpoint)
            if (listCode in 200..299 && !listBody.isNullOrBlank()) {
                parseReleasesArrayJson(listBody) ?: parsedLatest
            } else {
                parsedLatest ?: return@withContext GitHubReleaseFetchResult.Failure(
                    message = when {
                        latestCode == 404 -> "No published GitHub releases found yet for $cleanSlug."
                        latestCode == 403 -> "GitHub API rate limit reached. Please try again shortly."
                        latestCode > 0 -> "GitHub release check failed (HTTP $latestCode)."
                        else -> "Unable to reach GitHub. Check your internet connection."
                    },
                    httpCode = latestCode.takeIf { it > 0 }
                )
            }
        }

        if (resolvedRelease == null) {
            return@withContext GitHubReleaseFetchResult.Failure("No published releases found for $cleanSlug.")
        }

        // If release has a .sha256 checksum asset and no inline digest, fetch it (bounded to 64 KB)
        val enriched = if (resolvedRelease.sha256Digest == null && !resolvedRelease.checksumAssetUrl.isNullOrBlank()) {
            val checksumDigest = fetchSha256FromChecksumAsset(
                url = resolvedRelease.checksumAssetUrl,
                targetApkName = resolvedRelease.apkAssetName
            )
            if (checksumDigest != null) resolvedRelease.copy(sha256Digest = checksumDigest) else resolvedRelease
        } else {
            resolvedRelease
        }

        GitHubReleaseFetchResult.Success(enriched)
    }

    private fun executeGet(endpoint: String): Pair<Int, String?> {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(endpoint).openConnection() as? HttpURLConnection) ?: return -1 to null
            conn.requestMethod = "GET"
            conn.instanceFollowRedirects = true
            conn.connectTimeout = 10_000
            conn.readTimeout = 10_000
            conn.setRequestProperty("Accept", "application/vnd.github+json")
            conn.setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
            conn.setRequestProperty("User-Agent", "GymChal-Android-Updater")

            val code = conn.responseCode
            val body = if (code in 200..299) {
                conn.inputStream.bufferedReader().use { it.readText() }
            } else {
                null
            }
            code to body
        } catch (_: Exception) {
            -1 to null
        } finally {
            conn?.disconnect()
        }
    }

    private fun fetchSha256FromChecksumAsset(url: String, targetApkName: String?): String? {
        val (code, text) = executeGet(url)
        if (code !in 200..299 || text.isNullOrBlank()) return null
        val lines = text.lines()
        if (!targetApkName.isNullOrBlank()) {
            val matchingLine = lines.firstOrNull { it.contains(targetApkName, ignoreCase = true) }
            if (matchingLine != null) {
                standaloneSha256Regex.find(matchingLine)?.groupValues?.getOrNull(1)?.lowercase()?.let {
                    return it
                }
            }
        }
        return standaloneSha256Regex.find(text)?.groupValues?.getOrNull(1)?.lowercase()
    }

    internal fun parseReleasesArrayJson(jsonArrayText: String): GitHubReleaseResult? {
        val objects = splitTopLevelJsonObjects(jsonArrayText)
        val candidates = objects.mapNotNull { obj ->
            val isDraft = extractJsonBooleanField(obj, "draft") == true
            if (isDraft) null else parseReleaseJson(obj)
        }
        return candidates.firstOrNull { it.downloadUrl?.endsWith(".apk", ignoreCase = true) == true }
            ?: candidates.firstOrNull()
    }

    internal fun parseReleaseJson(jsonText: String): GitHubReleaseResult? {
        val rawTag = extractJsonStringField(jsonText, "tag_name")?.trim().orEmpty()
        val releaseName = extractJsonStringField(jsonText, "name")?.trim().orEmpty()
        val rawBody = extractJsonStringField(jsonText, "body").orEmpty()

        val publishedRaw = extractJsonStringField(jsonText, "published_at")?.trim().orEmpty()
        val releaseDate = if (publishedRaw.length >= 10) publishedRaw.take(10) else "Latest Release"
        val htmlUrl = extractJsonStringField(jsonText, "html_url")?.trim()?.takeIf { it.isNotBlank() }

        val assets = parseAssets(jsonText)
        val selectedApk = selectBestApkAsset(assets)
        val checksumAsset = assets.firstOrNull { asset ->
            val lower = asset.name.lowercase()
            lower.endsWith(".sha256") || lower.endsWith(".sha256sum") || lower == "checksums.txt"
        }

        val cleanVersion = resolveActualVersion(
            rawTag = rawTag,
            releaseName = releaseName,
            apkName = selectedApk?.name.orEmpty(),
            releaseBody = rawBody
        )
        if (cleanVersion.isBlank()) return null

        val sha256FromBody = extractSha256FromBody(rawBody, selectedApk?.name)
        val resolvedSha256 = selectedApk?.sha256Digest ?: sha256FromBody

        val bodyNotes = rawBody
            .lines()
            .map { it.trim().removePrefix("-").removePrefix("*").removePrefix("•").trim() }
            .filter {
                it.isNotBlank() &&
                    !it.startsWith("**Full Changelog**") &&
                    !it.startsWith("#")
            }
            .take(6)

        return GitHubReleaseResult(
            tagName = rawTag,
            version = cleanVersion,
            releaseName = releaseName.ifBlank { "v$cleanVersion" },
            releaseDate = releaseDate,
            downloadUrl = selectedApk?.downloadUrl ?: htmlUrl,
            apkAssetName = selectedApk?.name,
            apkSizeBytes = selectedApk?.sizeBytes ?: 0L,
            sha256Digest = resolvedSha256,
            checksumAssetUrl = checksumAsset?.downloadUrl,
            releasePageUrl = htmlUrl,
            highlights = bodyNotes,
            rawReleaseNotes = rawBody.trim()
        )
    }

    internal fun selectBestApkAsset(assets: List<GitHubReleaseAsset>): GitHubReleaseAsset? {
        val apkAssets = assets.filter {
            it.name.endsWith(".apk", ignoreCase = true) ||
                it.downloadUrl.substringBefore('?').endsWith(".apk", ignoreCase = true)
        }
        if (apkAssets.isEmpty()) return null
        return apkAssets.maxByOrNull { asset ->
            val nameLower = asset.name.lowercase()
            var score = 0
            if (nameLower.contains("gymchal")) score += 100
            if (nameLower.contains("release")) score += 30
            if (nameLower.contains("signed")) score += 10
            if (nameLower.contains("debug")) score -= 60
            if (nameLower.contains("unsigned")) score -= 50
            score
        }
    }

    internal fun resolveActualVersion(
        rawTag: String,
        releaseName: String = "",
        apkName: String = "",
        releaseBody: String = ""
    ): String {
        val tagCandidate = extractActualVersion(rawTag)
        if (tagCandidate.isNotBlank() && tagCandidate.count { it == '.' } >= 2) {
            return tagCandidate
        }
        val nameCandidate = extractActualVersion(releaseName)
        if (nameCandidate.isNotBlank() && nameCandidate.count { it == '.' } >= 2) {
            return nameCandidate
        }
        val apkCandidate = extractActualVersion(apkName)
        if (apkCandidate.isNotBlank() && apkCandidate.count { it == '.' } >= 2) {
            return apkCandidate
        }
        val bodyCandidate = extractActualVersion(
            releaseBody.lines().firstOrNull {
                it.contains("version", ignoreCase = true)
            }.orEmpty()
        )
        val nonRandomTag = tagCandidate.takeUnless { isRandomPushFraction(it) }.orEmpty()
        return listOf(nonRandomTag, nameCandidate, apkCandidate, bodyCandidate, tagCandidate)
            .firstOrNull { it.isNotBlank() }
            .orEmpty()
    }

    private fun isRandomPushFraction(versionText: String): Boolean {
        val parts = versionText.split('.')
        if (parts.size != 2) return false
        val major = parts[0].toIntOrNull() ?: return false
        val minor = parts[1].toIntOrNull() ?: return false
        return major == 0 && minor in 50..95
    }

    /**
     * Extracts the comparable numeric app version from tags that may include leading letters/plus
     * signs or random push `+0.55..+0.85` metadata (e.g., `+v1.0.12+0.67`, `a+0.72+1.0.12`,
     * `p+1.0.11+.74`, `+0.68-1.0.12`, `v1.2.0`).
     */
    fun extractActualVersion(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return ""

        // Split on `+` and whitespace so random push segments like `+0.67` or `+.74`
        // cannot mask the real semantic app version even if placed before or after it.
        val segments = trimmed.split('+', ' ', '\t')
            .map { it.trim() }
            .filter { it.isNotBlank() }

        // 1. Prefer any 3-part or 4-part semantic version (e.g. `1.0.12`, `2.1.0.4`)
        for (segment in segments) {
            semanticVersionRegex.find(segment)?.groupValues?.getOrNull(1)?.let { return it }
        }
        semanticVersionRegex.find(trimmed)?.groupValues?.getOrNull(1)?.let { return it }

        // 2. Fallback to 2-part versions, skipping `0.55..0.85` random push fractions when alternatives exist
        val twoPartCandidates = segments.mapNotNull { segment ->
            fallbackVersionRegex.find(segment)?.groupValues?.getOrNull(1)
        }
        twoPartCandidates.firstOrNull { !isRandomPushFraction(it) }?.let { return it }
        twoPartCandidates.firstOrNull()?.let { return it }

        fallbackVersionRegex.find(trimmed)?.groupValues?.getOrNull(1)?.let { return it }

        // 3. Final fallback: strip leading non-digits and take numeric prefix
        val firstDigitIdx = trimmed.indexOfFirst { it.isDigit() }
        if (firstDigitIdx < 0) return ""
        return trimmed.substring(firstDigitIdx)
            .substringBefore('+')
            .substringBefore('-')
            .takeWhile { it.isDigit() || it == '.' }
            .trimEnd('.')
    }

    fun isNewerVersion(remote: String, installed: String): Boolean {
        val cleanRemote = extractActualVersion(remote).ifBlank { remote.trim() }
        val cleanInstalled = extractActualVersion(installed).ifBlank { installed.trim() }
        val rParts = cleanRemote.split(".").filter { it.isNotBlank() }.map {
            it.takeWhile(Char::isDigit).toIntOrNull() ?: 0
        }
        val iParts = cleanInstalled.split(".").filter { it.isNotBlank() }.map {
            it.takeWhile(Char::isDigit).toIntOrNull() ?: 0
        }
        if (rParts.isEmpty() || iParts.isEmpty()) return false
        val maxLen = maxOf(rParts.size, iParts.size)
        for (idx in 0 until maxLen) {
            val r = rParts.getOrElse(idx) { 0 }
            val i = iParts.getOrElse(idx) { 0 }
            if (r > i) return true
            if (r < i) return false
        }
        return false
    }

    private fun extractSha256FromBody(body: String, targetApkName: String?): String? {
        if (body.isBlank()) return null
        if (!targetApkName.isNullOrBlank()) {
            val line = body.lines().firstOrNull { it.contains(targetApkName, ignoreCase = true) }
            if (line != null) {
                standaloneSha256Regex.find(line)?.groupValues?.getOrNull(1)?.lowercase()?.let { return it }
            }
        }
        labeledSha256Regex.find(body)?.groupValues?.getOrNull(1)?.lowercase()?.let { return it }
        return null
    }

    private fun parseAssets(jsonText: String): List<GitHubReleaseAsset> {
        val assetsKeyMatch = Regex(""""assets"\s*:\s*\[""").find(jsonText) ?: return emptyList()
        val arrayStart = assetsKeyMatch.range.last
        val arrayBody = extractBalancedBracketSlice(jsonText, arrayStart, '[', ']') ?: return emptyList()
        val assetObjects = splitTopLevelJsonObjects(arrayBody)

        return assetObjects.mapNotNull { assetJson ->
            val downloadUrl = extractJsonStringField(assetJson, "browser_download_url")?.trim()
                ?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val name = extractJsonStringField(assetJson, "name")?.trim()
                ?.takeIf { it.isNotBlank() }
                ?: downloadUrl.substringAfterLast('/').substringBefore('?')
            val sizeBytes = extractJsonLongField(assetJson, "size") ?: 0L
            val rawDigest = extractJsonStringField(assetJson, "digest")?.trim()
            val sha256 = rawDigest
                ?.takeIf { it.startsWith("sha256:", ignoreCase = true) }
                ?.substringAfter(':')
                ?.trim()
                ?.takeIf { it.length == 64 && it.all { c -> c in '0'..'9' || c in 'a'..'f' || c in 'A'..'F' } }
                ?.lowercase()

            GitHubReleaseAsset(
                name = name,
                downloadUrl = downloadUrl,
                sizeBytes = sizeBytes,
                sha256Digest = sha256
            )
        }
    }

    private fun splitTopLevelJsonObjects(jsonArray: String): List<String> {
        val objects = mutableListOf<String>()
        var inString = false
        var escaped = false
        var depth = 0
        var objStart = -1

        for (i in jsonArray.indices) {
            val ch = jsonArray[i]
            if (escaped) {
                escaped = false
                continue
            }
            if (ch == '\\' && inString) {
                escaped = true
                continue
            }
            if (ch == '"') {
                inString = !inString
                continue
            }
            if (inString) continue

            if (ch == '{') {
                if (depth == 0) objStart = i
                depth++
            } else if (ch == '}') {
                depth--
                if (depth == 0 && objStart >= 0) {
                    objects.add(jsonArray.substring(objStart, i + 1))
                    objStart = -1
                }
            }
        }
        return objects
    }

    private fun extractBalancedBracketSlice(text: String, startIdx: Int, open: Char, close: Char): String? {
        if (startIdx !in text.indices || text[startIdx] != open) return null
        var inString = false
        var escaped = false
        var depth = 0
        for (i in startIdx until text.length) {
            val ch = text[i]
            if (escaped) {
                escaped = false
                continue
            }
            if (ch == '\\' && inString) {
                escaped = true
                continue
            }
            if (ch == '"') {
                inString = !inString
                continue
            }
            if (inString) continue
            if (ch == open) depth++
            else if (ch == close) {
                depth--
                if (depth == 0) return text.substring(startIdx, i + 1)
            }
        }
        return null
    }

    private fun extractJsonLongField(json: String, fieldName: String): Long? {
        val match = Regex(""""${Regex.escape(fieldName)}"\s*:\s*(\d+)""").find(json) ?: return null
        return match.groupValues.getOrNull(1)?.toLongOrNull()
    }

    private fun extractJsonBooleanField(json: String, fieldName: String): Boolean? {
        val match = Regex(""""${Regex.escape(fieldName)}"\s*:\s*(true|false)""").find(json) ?: return null
        return match.groupValues.getOrNull(1)?.toBooleanStrictOrNull()
    }

    private fun extractJsonStringField(json: String, fieldName: String): String? =
        extractAllJsonStringFields(json, fieldName).firstOrNull()

    private fun extractAllJsonStringFields(json: String, fieldName: String): List<String> {
        val results = mutableListOf<String>()
        val keyPattern = Regex(""""${Regex.escape(fieldName)}"\s*:\s*"""")
        for (match in keyPattern.findAll(json)) {
            var idx = match.range.last + 1
            val sb = StringBuilder()
            while (idx < json.length) {
                val ch = json[idx]
                if (ch == '"') break
                if (ch == '\\' && idx + 1 < json.length) {
                    val next = json[idx + 1]
                    when (next) {
                        'n' -> sb.append('\n')
                        'r' -> sb.append('\r')
                        't' -> sb.append('\t')
                        '\\' -> sb.append('\\')
                        '"' -> sb.append('"')
                        '/' -> sb.append('/')
                        'u' -> {
                            if (idx + 5 < json.length) {
                                val hex = json.substring(idx + 2, idx + 6)
                                val codePoint = hex.toIntOrNull(16)
                                if (codePoint != null) {
                                    sb.append(codePoint.toChar())
                                    idx += 6
                                    continue
                                }
                            }
                            sb.append('u')
                        }
                        else -> sb.append(next)
                    }
                    idx += 2
                } else {
                    sb.append(ch)
                    idx++
                }
            }
            results.add(sb.toString())
        }
        return results
    }
}
