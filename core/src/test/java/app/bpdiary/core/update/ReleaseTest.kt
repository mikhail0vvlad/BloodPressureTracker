package app.bpdiary.core.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReleaseTest {
    @Test fun `version code from tag`() {
        assertEquals(10_203L, versionCodeOf("v1.2.3"))
        assertEquals(20_000L, versionCodeOf("2.0.0"))
        assertEquals(19_999L, versionCodeOf("v1.99.99"))
    }

    @Test fun `bad tags are ignored`() {
        assertNull(versionCodeOf("v1.2"))
        assertNull(versionCodeOf("v1.100.0"))
        assertNull(versionCodeOf("v1.2.3-beta"))
        assertNull(versionCodeOf("latest"))
    }

    @Test fun `picks asset by name`() {
        val json = """
            {"tag_name": "v1.1.0", "assets": [
              {"name": "bpdiary-son.apk", "size": 200, "browser_download_url": "https://example.com/son.apk"},
              {"name": "bpdiary-mom.apk", "size": 100, "browser_download_url": "https://example.com/mom.apk"}
            ]}
        """
        assertEquals(Release(10_100, "1.1.0", "https://example.com/mom.apk", 100), parseRelease(json, "bpdiary-mom.apk"))
    }

    @Test fun `missing asset or bad tag gives null`() {
        assertNull(parseRelease("""{"tag_name": "v1.1.0", "assets": []}""", "bpdiary-mom.apk"))
        assertNull(parseRelease("""{"tag_name": "nightly", "assets": [{"name": "bpdiary-mom.apk", "browser_download_url": "x"}]}""", "bpdiary-mom.apk"))
    }
}
