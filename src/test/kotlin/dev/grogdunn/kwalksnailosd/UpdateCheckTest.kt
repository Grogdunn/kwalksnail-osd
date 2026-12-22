package dev.grogdunn.kwalksnailosd

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class UpdateCheckTest {
    @Test
    fun parsesTagNameAndReleaseHtmlUrlFromGitHubPayload() {
        val release = parseLatestRelease(GITHUB_LATEST_RELEASE_JSON)
        assertNotNull(release)
        assertEquals("v1.5.0", release.tagName)
        assertEquals("https://github.com/Grogdunn/kwalksnail-osd/releases/tag/v1.5.0", release.htmlUrl)
    }

    @Test
    fun nestedHtmlUrlFieldsAreIgnored() {
        val json = """
            {
              "html_url": "https://github.com/Grogdunn/kwalksnail-osd/releases/tag/v1.6.0",
              "author": { "html_url": "https://github.com/apps/github-actions" },
              "tag_name": "v1.6.0",
              "assets": [ { "uploader": { "html_url": "https://github.com/ghost" } } ]
            }
        """.trimIndent()
        val release = parseLatestRelease(json)
        assertEquals("v1.6.0", release?.tagName)
        assertEquals("https://github.com/Grogdunn/kwalksnail-osd/releases/tag/v1.6.0", release?.htmlUrl)
    }

    @Test
    fun escapedCharactersInJsonStringsAreDecoded() {
        val json = """{"tag_name":"v1.7.0","html_url":"https:\/\/github.com\/Grogdunn\/kwalksnail-osd\/releases\/tag\/v1.7.0"}"""
        val release = parseLatestRelease(json)
        assertEquals("v1.7.0", release?.tagName)
        assertEquals("https://github.com/Grogdunn/kwalksnail-osd/releases/tag/v1.7.0", release?.htmlUrl)
    }

    @Test
    fun missingOrMalformedPayloadsReturnNull() {
        assertNull(parseLatestRelease(""))
        assertNull(parseLatestRelease("[]"))
        assertNull(parseLatestRelease("""{"html_url":"https://github.com/Grogdunn/kwalksnail-osd/releases/tag/v1.5.0"}"""))
        assertNull(parseLatestRelease("""{"tag_name":""}"""))
        assertNull(parseLatestRelease("""{"tag_name":null}"""))
        assertNull(jsonTopLevelString("{", "tag_name"))
    }

    @Test
    fun newerReleaseProducesAnUpdateNotice() {
        val update = availableUpdateFromRelease(
            currentVersion = "1.4.0",
            tagName = "v1.5.0",
            htmlUrl = "https://github.com/Grogdunn/kwalksnail-osd/releases/tag/v1.5.0",
        )
        assertEquals(AvailableUpdate("1.5.0", "https://github.com/Grogdunn/kwalksnail-osd/releases/tag/v1.5.0"), update)
    }

    @Test
    fun sameOrOlderReleaseDoesNotNotify() {
        assertNull(availableUpdateFromRelease("1.4.0", "v1.4.0", "https://github.com/Grogdunn/kwalksnail-osd/releases/tag/v1.4.0"))
        assertNull(availableUpdateFromRelease("1.4.0", "v1.3.2", "https://github.com/Grogdunn/kwalksnail-osd/releases/tag/v1.3.2"))
        assertNull(availableUpdateFromRelease("1.10.0", "v1.4.0", null))
    }

    @Test
    fun unsafeOrMissingHtmlUrlFallsBackToTheLatestReleasePage() {
        val missing = availableUpdateFromRelease("1.4.0", "v1.5.0", null)
        assertEquals(LATEST_RELEASE_PAGE, missing?.releaseUrl)

        val http = availableUpdateFromRelease("1.4.0", "v1.5.0", "http://github.com/Grogdunn/kwalksnail-osd/releases/tag/v1.5.0")
        assertEquals(LATEST_RELEASE_PAGE, http?.releaseUrl)

        val foreign = availableUpdateFromRelease("1.4.0", "v1.5.0", "https://example.com/not-github")
        assertEquals(LATEST_RELEASE_PAGE, foreign?.releaseUrl)
    }

    @Test
    fun checkerUsesParsedReleaseAndSwallowsFetchFailures() {
        val newer = UpdateChecker.checkForUpdate("1.4.0") { GITHUB_LATEST_RELEASE_JSON }
        assertEquals("1.5.0", newer?.version)

        val current = UpdateChecker.checkForUpdate("1.5.0") { GITHUB_LATEST_RELEASE_JSON }
        assertNull(current)

        val failed = UpdateChecker.checkForUpdate("1.4.0") { error("offline") }
        assertNull(failed)

        val empty = UpdateChecker.checkForUpdate("1.4.0") { null }
        assertNull(empty)
    }

    @Test
    fun packagedAppVersionIsValidSemver() {
        assertNotNull(parseSemanticVersion(APP_VERSION))
        assertFalse(isNewerVersion("v$APP_VERSION", APP_VERSION))
        assertTrue(isSafeReleaseUrl(LATEST_RELEASE_PAGE))
        assertTrue(isSafeReleaseUrl("https://github.com/Grogdunn/kwalksnail-osd/releases/tag/v1.5.0"))
        assertFalse(isSafeReleaseUrl("javascript:alert(1)"))
    }

    private companion object {
        val GITHUB_LATEST_RELEASE_JSON = """
            {
              "url": "https://api.github.com/repos/Grogdunn/kwalksnail-osd/releases/1",
              "html_url": "https://github.com/Grogdunn/kwalksnail-osd/releases/tag/v1.5.0",
              "tag_name": "v1.5.0",
              "name": "v1.5.0",
              "draft": false,
              "prerelease": false,
              "author": {
                "login": "github-actions[bot]",
                "html_url": "https://github.com/apps/github-actions"
              },
              "assets": [
                {
                  "name": "kwalksnail-osd-linux-x64.zip",
                  "uploader": { "html_url": "https://github.com/apps/github-actions" }
                }
              ]
            }
        """.trimIndent()
    }
}
