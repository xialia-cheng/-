package com.example

import com.example.update.AppUpdateManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class AppUpdateManagerTest {

    @Test
    fun `semantic version comparison handles multi-digit and v-prefixed tags`() {
        assertTrue(AppUpdateManager.isNewerVersion("v9.0", "8.0"))
        assertTrue(AppUpdateManager.isNewerVersion("10.0", "9.9"))
        assertTrue(AppUpdateManager.isNewerVersion("8.1", "8.0"))
        assertTrue(AppUpdateManager.isNewerVersion("v9.1", "9.0"))
        assertFalse(AppUpdateManager.isNewerVersion("v9.0", "9.0"))
        assertFalse(AppUpdateManager.isNewerVersion("v8.0", "8.0"))
        assertFalse(AppUpdateManager.isNewerVersion("7.9", "8.0"))
    }

    @Test
    fun `mirror URL builder puts China acceleration proxies before direct GitHub`() {
        val raw = "https://github.com/xialia-cheng/-/releases/download/v8.0/douluo-v8.0-release.apk"
        val mirrors = AppUpdateManager.buildMirrorDownloadUrls(raw)
        assertTrue(mirrors.size >= 4)
        assertTrue(mirrors.first().second.startsWith("https://gh-proxy.com/"))
        assertEquals(raw, mirrors.last().second)
    }

    @Test
    fun `parseReleaseJson extracts tag, notes, size, and APK download url`() {
        val sample = """
            {
              "tag_name": "v9.0",
              "name": "逗罗大陆：神王之路 v9.0",
              "body": "新增武魂与平衡优化",
              "html_url": "https://github.com/xialia-cheng/-/releases/tag/v9.0",
              "assets": [
                {
                  "name": "douluo-v9.0-release.apk",
                  "size": 12345678,
                  "browser_download_url": "https://github.com/xialia-cheng/-/releases/download/v9.0/douluo-v9.0-release.apk"
                }
              ]
            }
        """.trimIndent()
        val info = AppUpdateManager.parseReleaseJson(sample)
        assertNotNull(info)
        assertEquals("9.0", info!!.versionName)
        assertEquals("v9.0", info.tagName)
        assertEquals(12345678L, info.apkSizeBytes)
        assertTrue(info.apkDownloadUrl.endsWith("douluo-v9.0-release.apk"))
    }
}
