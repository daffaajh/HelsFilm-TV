package com.anyfilm.app

import com.anyfilm.app.data.mediaHeaders
import com.anyfilm.app.data.backend.defaultDeviceName
import com.anyfilm.app.data.backend.devicePlatform
import com.anyfilm.app.data.download.downloadExtension
import com.anyfilm.app.data.download.isHlsUrl
import com.anyfilm.app.data.download.isHttpsUrl
import com.anyfilm.app.data.download.isSafeDocumentName
import com.anyfilm.app.data.download.sanitizeDownloadTitle
import com.anyfilm.app.data.network.DohProvider
import com.anyfilm.app.data.subtitle.parseSubtitleCues
import com.anyfilm.app.ui.components.parsePairingQrToken
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Offline checks for the Android port that run on the local JVM
 * (`testDebugUnitTest`) without a device or network.
 */
class AndroidPortTest {
    @Test
    fun deviceIdentityIsAndroid() {
        assertEquals("androidtv", devicePlatform())
        assertTrue(defaultDeviceName().isNotBlank())
    }

    @Test
    fun mediaHeadersKeepEdgeCdnFreeOfBrowserReferer() {
        val headers = mediaHeaders(
            "Referer=https://movieboxhd.net/;Origin=https://movieboxhd.net;Edge-Cache-Cookie=abc=1",
            "https://bcdnt.hakunaymatata.com/bt/clip.mp4?sign=a",
        )
        assertNull(headers["Referer"])
        assertNull(headers["Origin"])
        assertEquals("Edge-Cache-Cookie=abc=1", headers["Cookie"])
        assertTrue(headers["User-Agent"]!!.isNotBlank())
    }

    @Test
    fun playbackSourcesAreClassified() {
        assertTrue(isHlsUrl("https://cdn.example/master.m3u8?token=1"))
        assertFalse(isHlsUrl("https://cdn.example/video.mp4?token=1"))
    }

    @Test
    fun downloadNamingIsFilesystemSafe() {
        assertEquals("_con", sanitizeDownloadTitle("con"))
        assertEquals("Film.2026", sanitizeDownloadTitle("Film.2026"))
        assertEquals(".mp4", downloadExtension("https://cdn.example/play.php?id=1"))
        assertEquals(".webm", downloadExtension("https://cdn.example/clip.WEBM?token=1"))
    }

    @Test
    fun documentNamesCannotEscapeTheDocumentsDirectory() {
        assertTrue(isSafeDocumentName("Film.2026-1a2b3c4d.mp4"))
        assertTrue(isSafeDocumentName("downloads-jobs.json"))
        assertFalse(isSafeDocumentName(""))
        assertFalse(isSafeDocumentName("."))
        assertFalse(isSafeDocumentName(".."))
        assertFalse(isSafeDocumentName("../anyfilm_secure.xml"))
        assertFalse(isSafeDocumentName("sub/dir.mp4"))
        assertFalse(isSafeDocumentName("sub\\dir.mp4"))
        assertFalse(isSafeDocumentName("film.mp4\u0000.part"))
        assertFalse(isSafeDocumentName("/data/data/com.anyfilm.app/files/documents/x.mp4"))
    }

    @Test
    fun backgroundTransfersAreHttpsOnly() {
        assertTrue(isHttpsUrl("https://cdn.example/video.mp4?token=1"))
        assertTrue(isHttpsUrl("HTTPS://cdn.example/video.mp4"))
        assertFalse(isHttpsUrl("http://cdn.example/video.mp4"))
        assertFalse(isHttpsUrl("https://"))
        assertFalse(isHttpsUrl("file:///data/local/tmp/x.mp4"))
        assertFalse(isHttpsUrl(" https://cdn.example/video.mp4"))
    }

    @Test
    fun dohProviderNamesParseCaseInsensitively() {
        assertEquals(DohProvider.Cloudflare, DohProvider.fromName("cloudflare"))
        assertEquals(DohProvider.Off, DohProvider.fromName("OFF"))
        assertNull(DohProvider.fromName("unknown"))
        assertFalse(DohProvider.Off.enabled)
    }

    @Test
    fun subtitleParserHandlesBomCrlfVttSettingsAndTags() {
        val raw = "\uFEFFWEBVTT\r\n\r\n" +
            "cue-1\r\n" +
            "00:00:01.000 --> 00:00:03.500\talign:start position:10%\r\n" +
            "{\\an8}<i>Halo</i> <font color=\"#fff\">Dunia</font> &amp; TV\r\n\r\n" +
            "2\r\n" +
            "00:00:04,000 --> 00:00:05,000\r\n" +
            "<i></i>\r\n"
        val cues = parseSubtitleCues(raw)
        assertEquals(1, cues.size)
        assertEquals(1_000L, cues[0].startMs)
        assertEquals(3_500L, cues[0].endMs)
        assertEquals("Halo Dunia & TV", cues[0].text)
    }

    @Test
    fun pairingQrParserAcceptsCompactTokenPayload() {
        val token = "AbCdEfGhIjKlMnOpQrStUvWx123456"
        assertEquals(token, parsePairingQrToken("helsfilm://pair?token=$token"))
        assertEquals(token, parsePairingQrToken("helsfilm://pair?token=$token&server=https://example.com"))
        assertNull(parsePairingQrToken("https://example.com/pair?token=$token"))
    }
}
