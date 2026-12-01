package com.example.isomerizationcalculation;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** The latest GitHub release: its tag and the link of its .apk file (no Android dependencies). */
final class UpdateInfo {

    private static final Pattern TAG = Pattern.compile("\"tag_name\"\\s*:\\s*\"([^\"]+)\"");
    private static final Pattern APK = Pattern.compile(
            "\"browser_download_url\"\\s*:\\s*\"(https://[^\"]+?\\.apk)\"", Pattern.CASE_INSENSITIVE);

    final String tag;
    final String apkUrl;

    private UpdateInfo(String tag, String apkUrl) {
        this.tag = tag;
        this.apkUrl = apkUrl;
    }

    /** Reads the answer of /releases/latest; null when it has no tag or no .apk file. */
    static UpdateInfo parse(String json) {
        if (json == null) return null;
        Matcher t = TAG.matcher(json);
        Matcher a = APK.matcher(json);
        if (!t.find() || !a.find()) return null;
        String url = a.group(1).replace("\\/", "/");
        // Only files hosted by GitHub itself are accepted.
        if (!url.startsWith("https://github.com/")) return null;
        return new UpdateInfo(t.group(1), url);
    }
}
