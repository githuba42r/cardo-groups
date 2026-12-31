package com.a42r.cardogroups

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdatesTest {
    @Test fun comparesVersionsNumerically() {
        assertTrue(Updates.isNewer("0.10.0", "0.9.5"))
        assertTrue(Updates.isNewer("1.0.0", "0.99.99"))
        assertFalse(Updates.isNewer("0.3.0", "0.3.0"))
        assertFalse(Updates.isNewer("0.2.9", "0.3.0"))
        assertTrue(Updates.isNewer("0.3.1-rc.1", "0.3.0"))
    }

    @Test fun picksTheApkOfANewerRelease() {
        val json = """{"tag_name":"v0.4.0","html_url":"https://x/r","assets":[
            {"name":"notes.txt","browser_download_url":"https://x/n"},
            {"name":"cardo-groups-0.4.0.apk","browser_download_url":"https://x/a.apk"}]}"""
        assertEquals(UpdateInfo("0.4.0", "https://x/a.apk", "https://x/r"), Updates.parse(json, "0.3.0"))
    }

    @Test fun ignoresCurrentOrApklessReleases() {
        val same = """{"tag_name":"v0.3.0","html_url":"u","assets":[{"name":"a.apk","browser_download_url":"d"}]}"""
        assertNull(Updates.parse(same, "0.3.0"))
        assertNull(Updates.parse("""{"tag_name":"v0.4.0","html_url":"u","assets":[]}""", "0.3.0"))
    }
}
