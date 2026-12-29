package com.droply.app

import com.droply.app.data.DownloadLocationMode
import com.droply.app.data.DroplyPreferences
import com.droply.app.data.models.audioQualityDisplayLabel
import com.droply.app.data.models.estimateFormattedSize
import com.droply.app.data.models.formatSizeBytes
import com.droply.app.data.models.isAudioQualityId
import com.droply.app.engine.EngineErrorClassifier
import com.droply.app.engine.UpdateManager
import com.droply.app.engine.YoutubeDLEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DroplyAndroidUnitTest {

    @Test
    fun errorClassifierMapsBotAndOutdatedCorrectly() {
        val bot = EngineErrorClassifier.classify("ERROR: [youtube] Sign in to confirm you're not a bot.")
        assertEquals("BOT_CHECK", bot.code)
        assertEquals("Platform Auth", bot.source)

        val age = EngineErrorClassifier.classify("Sign in to confirm your age")
        assertEquals("AGE_RESTRICTED", age.code)

        val outdated = EngineErrorClassifier.classify("HTTP Error 403: Forbidden; n challenge solving failed")
        assertEquals("ENGINE_OUTDATED", outdated.code)
        assertEquals("Extractor", outdated.source)

        val net = EngineErrorClassifier.classify("Unable to resolve host: timed out")
        assertEquals("NETWORK_ERROR", net.code)
    }

    @Test
    fun netscapeCookieValidationRejectsInvalidText() {
        assertFalse(DroplyPreferences.isValidNetscapeCookieContent(""))
        assertFalse(DroplyPreferences.isValidNetscapeCookieContent("hello world random cookies"))
        assertTrue(DroplyPreferences.isValidNetscapeCookieContent("# Netscape HTTP Cookie File\n"))
        assertTrue(
            DroplyPreferences.isValidNetscapeCookieContent(
                ".youtube.com\tTRUE\t/\tTRUE\t1750000000\tSID\tvalue123\n"
            )
        )
    }

    @Test
    fun versionComparisonHandlesSemver() {
        assertTrue(UpdateManager.isVersionNewer("1.5.0", "1.4.4"))
        assertTrue(UpdateManager.isVersionNewer("1.4.5", "1.4.4"))
        assertFalse(UpdateManager.isVersionNewer("1.4.4", "1.4.4"))
        assertFalse(UpdateManager.isVersionNewer("1.4.3", "1.4.4"))
        assertTrue(UpdateManager.isTrustedUpdateUrl("https://github.com/Amlan-Sarkar/Droply/releases/download/v1.4.7/Droply-Android.apk"))
        assertTrue(UpdateManager.isTrustedUpdateUrl("https://objects.githubusercontent.com/some/path.apk"))
        assertFalse(UpdateManager.isTrustedUpdateUrl("http://github.com/Amlan-Sarkar/Droply/Droply-Android.apk"))
        assertFalse(UpdateManager.isTrustedUpdateUrl("https://evil.example.com/fake.apk"))
    }

    @Test
    fun urlSanitizerAndCleanUrlWork() {
        val ig = YoutubeDLEngine.sanitizeTrackingParams("https://www.instagram.com/reel/ABC/?igsh=xyz")
        assertEquals("https://www.instagram.com/reel/ABC/", ig)

        val redditShare = YoutubeDLEngine.sanitizeTrackingParams("https://www.reddit.com/r/videos/s/abc123?utm=1")
        assertEquals("https://www.reddit.com/r/videos/s/abc123?utm=1", redditShare)

        assertEquals("https://youtu.be/dQw4w9WgXcQ", MainActivity.cleanUrl("Check this https://youtu.be/dQw4w9WgXcQ!"))
        assertNull(MainActivity.cleanUrl("No link here"))
    }

    @Test
    fun audioHelpersAndSizeEstimationWork() {
        assertTrue(isAudioQualityId("audio_mp3"))
        assertTrue(isAudioQualityId("audio_wav"))
        assertFalse(isAudioQualityId("1080p"))
        assertEquals("Audio (OPUS)", audioQualityDisplayLabel("audio_opus"))
        assertEquals("1.0 MB", formatSizeBytes(1024L * 1024L))
        assertTrue(estimateFormattedSize(120, 320, 2).contains("2 items"))
    }

    @Test
    fun downloadLocationHelpersFormatAndFallbackCleanly() {
        assertEquals(DownloadLocationMode.MEDIA_LIBRARY, DownloadLocationMode.fromKey("unknown_mode"))
        assertEquals(DownloadLocationMode.DOWNLOADS, DownloadLocationMode.fromKey("downloads"))
        assertEquals(
            "Movies/MyClips",
            DroplyPreferences.formatTreeUriDisplayName(
                "content://com.android.externalstorage.documents/tree/primary%3AMovies%2FMyClips"
            )
        )
        assertEquals(
            "Download/Dump",
            DroplyPreferences.formatTreeUriDisplayName(
                "content://com.android.providers.downloads.documents/tree/raw%3A%2Fstorage%2Femulated%2F0%2FDownload%2FDump"
            )
        )
    }
}
