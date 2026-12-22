package dev.grogdunn.kwalksnailosd

import io.github.oshai.kotlinlogging.KotlinLogging
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration

internal const val LATEST_RELEASE_API =
    "https://api.github.com/repos/Grogdunn/kwalksnail-osd/releases/latest"
internal const val LATEST_RELEASE_PAGE =
    "https://github.com/Grogdunn/kwalksnail-osd/releases/latest"

private val logger = KotlinLogging.logger {}

internal data class AvailableUpdate(
    val version: String,
    val releaseUrl: String,
)

internal data class LatestRelease(
    val tagName: String,
    val htmlUrl: String?,
)

internal fun parseLatestRelease(body: String): LatestRelease? {
    val tagName = jsonTopLevelString(body, "tag_name")?.trim().orEmpty()
    if (tagName.isEmpty()) return null
    val htmlUrl = jsonTopLevelString(body, "html_url")?.trim()?.takeIf { it.isNotEmpty() }
    return LatestRelease(tagName = tagName, htmlUrl = htmlUrl)
}

internal fun availableUpdateFromRelease(
    currentVersion: String,
    tagName: String,
    htmlUrl: String?,
): AvailableUpdate? {
    if (!isNewerVersion(tagName, currentVersion)) return null
    return AvailableUpdate(
        version = displayVersion(tagName),
        releaseUrl = htmlUrl?.takeIf(::isSafeReleaseUrl) ?: LATEST_RELEASE_PAGE,
    )
}

internal fun isSafeReleaseUrl(url: String): Boolean {
    val uri = runCatching { URI(url) }.getOrNull() ?: return false
    val host = uri.host ?: return false
    return uri.scheme.equals("https", ignoreCase = true) &&
        (host.equals("github.com", ignoreCase = true) || host.equals("www.github.com", ignoreCase = true))
}

/**
 * Queries GitHub for the latest release. Failures stay in the log: offline, rate limits,
 * and parse errors must never interrupt startup or reach the UI.
 */
internal object UpdateChecker {
    fun checkForUpdate(
        currentVersion: String = APP_VERSION,
        fetchLatestRelease: () -> String? = { fetchLatestReleaseJson(currentVersion) },
    ): AvailableUpdate? {
        return try {
            val body = fetchLatestRelease() ?: return null
            val release = parseLatestRelease(body)
            if (release == null) {
                logger.info { "Update check skipped: latest release JSON was missing tag_name" }
                return null
            }
            availableUpdateFromRelease(currentVersion, release.tagName, release.htmlUrl)
        } catch (exception: Exception) {
            logger.info(exception) { "Update check skipped" }
            null
        }
    }

    fun fetchLatestReleaseJson(
        currentVersion: String,
        endpoint: URI = URI.create(LATEST_RELEASE_API),
        client: HttpClient = defaultHttpClient(),
        closeClient: Boolean = true,
    ): String? {
        return try {
            val request = HttpRequest.newBuilder(endpoint)
                .timeout(Duration.ofSeconds(6))
                .header("User-Agent", "kwalksnail-osd/$currentVersion")
                .header("Accept", "application/vnd.github+json")
                .GET()
                .build()
            val response = client.send(request, HttpResponse.BodyHandlers.ofString())
            if (response.statusCode() != 200) {
                logger.info { "Update check skipped: GitHub returned HTTP ${response.statusCode()}" }
                null
            } else {
                response.body()
            }
        } catch (exception: Exception) {
            logger.info(exception) { "Update check skipped" }
            null
        } finally {
            if (closeClient) client.close()
        }
    }

    fun defaultHttpClient(): HttpClient = HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(4))
        .followRedirects(HttpClient.Redirect.NORMAL)
        .build()
}
