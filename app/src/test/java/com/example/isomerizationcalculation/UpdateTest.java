package com.example.isomerizationcalculation;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class UpdateTest {

    @Test
    public void comparesVersions() {
        assertTrue(VersionCompare.isNewer("v1.7.3", "1.7.2"));
        assertTrue(VersionCompare.isNewer("1.10", "1.9.9"));
        assertTrue(VersionCompare.isNewer("2.0", "1.99.99"));
        assertTrue(VersionCompare.isNewer("1.8", "1.7.2"));
        assertFalse(VersionCompare.isNewer("1.7.2", "1.7.2"));
        assertFalse(VersionCompare.isNewer("v1.7.2", "1.7.2"));
        assertFalse(VersionCompare.isNewer("1.7", "1.7.0"));
        assertFalse(VersionCompare.isNewer("1.6.9", "1.7.2"));
        assertTrue(VersionCompare.isNewer("v1.7.3-beta", "1.7.2"));
    }

    @Test
    public void neverOffersSomethingThatIsNotAVersion() {
        assertFalse(VersionCompare.isNewer("latest", "1.0"));
        assertFalse(VersionCompare.isNewer("", "1.0"));
        assertFalse(VersionCompare.isNewer(null, "1.0"));
        assertFalse(VersionCompare.isNewer("v", "1.0"));
    }

    private static final String RELEASE = "{\"url\":\"https://api.github.com/x\",\"tag_name\":\"v1.8.0\","
            + "\"name\":\"1.8\",\"assets\":[{\"name\":\"notes.txt\",\"browser_download_url\":"
            + "\"https://github.com/o/r/releases/download/v1.8.0/notes.txt\"},{\"name\":\"app.apk\","
            + "\"size\":123,\"browser_download_url\":"
            + "\"https://github.com/o/r/releases/download/v1.8.0/app-release.apk\"}]}";

    @Test
    public void readsTheLatestRelease() {
        UpdateInfo i = UpdateInfo.parse(RELEASE);
        assertEquals("v1.8.0", i.tag);
        assertEquals("https://github.com/o/r/releases/download/v1.8.0/app-release.apk", i.apkUrl);
    }

    @Test
    public void rejectsReleasesWithoutApkOrFromOtherHosts() {
        assertEquals(null, UpdateInfo.parse(null));
        assertEquals(null, UpdateInfo.parse("{\"message\":\"Not Found\"}"));
        assertEquals(null, UpdateInfo.parse("{\"tag_name\":\"v2\",\"assets\":[]}"));
        assertEquals(null, UpdateInfo.parse("{\"tag_name\":\"v2\",\"assets\":[{\"browser_download_url\":"
                + "\"https://evil.example.com/app.apk\"}]}"));
        assertEquals(null, UpdateInfo.parse("{\"tag_name\":\"v2\",\"assets\":[{\"browser_download_url\":"
                + "\"http://github.com/o/r/app.apk\"}]}"));
    }
}
