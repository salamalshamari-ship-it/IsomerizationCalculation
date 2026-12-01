package com.example.isomerizationcalculation;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Process;
import android.provider.Settings;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AlertDialog;
import androidx.core.content.FileProvider;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Looks for a newer release on GitHub in the background, asks before doing anything, then
 * downloads the .apk and hands it to Android's installer. The update replaces the app in place,
 * so the history database and the Excel file are not touched.
 *
 * The app must be signed with the same key every time, or Android refuses the update.
 */
final class UpdateManager {

    /** "owner/repository" of the public GitHub repository that holds the releases. */
    static final String REPO = "OWNER/REPO";

    private static final String PREFS = "update";
    private static final String KEY_NEXT_CHECK = "next_check";
    private static final long CHECK_EVERY_MS = 12L * 60 * 60 * 1000;
    private static final long ASK_AGAIN_MS = 24L * 60 * 60 * 1000;
    private static final int TIMEOUT_MS = 10_000;
    private static final String APK_NAME = "update.apk";

    /** An apk that is downloaded and waits for the "install unknown apps" permission. */
    private static File pendingApk;
    private static boolean busy;

    private UpdateManager() {}

    private static boolean configured() {
        return REPO.matches("[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+") && !REPO.equals("OWNER/REPO");
    }

    /** Starts the check on a low-priority thread; the screen is never blocked or changed. */
    static void checkInBackground(Activity activity) {
        if (!configured() || busy) return;
        Context app = activity.getApplicationContext();
        SharedPreferences prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        if (System.currentTimeMillis() < prefs.getLong(KEY_NEXT_CHECK, 0)) return;

        Thread t = new Thread(() -> {
            Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND);
            try {
                Thread.sleep(3000); // let the screen settle first
                UpdateInfo info = UpdateInfo.parse(httpGet("https://api.github.com/repos/" + REPO
                        + "/releases/latest"));
                String local = localVersion(app);
                if (info != null && VersionCompare.isNewer(info.tag, local)) {
                    activity.runOnUiThread(() -> ask(activity, info, local));
                } else {
                    prefs.edit().putLong(KEY_NEXT_CHECK,
                            System.currentTimeMillis() + CHECK_EVERY_MS).apply();
                }
            } catch (Exception ignored) {
                // no network or GitHub unreachable: stay silent and try at the next launch
            }
        }, "update-check");
        t.setDaemon(true);
        t.start();
    }

    private static String localVersion(Context ctx) throws PackageManager.NameNotFoundException {
        PackageInfo p = ctx.getPackageManager().getPackageInfo(ctx.getPackageName(), 0);
        return p.versionName == null ? "0" : p.versionName;
    }

    private static String httpGet(String address) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(address).openConnection();
        c.setConnectTimeout(TIMEOUT_MS);
        c.setReadTimeout(TIMEOUT_MS);
        c.setRequestProperty("Accept", "application/vnd.github+json");
        c.setRequestProperty("User-Agent", "IsomerizationCalculation");
        try {
            if (c.getResponseCode() != 200) throw new IOException("HTTP " + c.getResponseCode());
            try (InputStream in = c.getInputStream()) {
                java.io.ByteArrayOutputStream b = new java.io.ByteArrayOutputStream();
                byte[] buf = new byte[8192];
                int n;
                while ((n = in.read(buf)) > 0) b.write(buf, 0, n);
                return new String(b.toByteArray(), StandardCharsets.UTF_8);
            }
        } finally {
            c.disconnect();
        }
    }

    // ----- asking -----

    private static boolean gone(Activity a) {
        return a.isFinishing() || a.isDestroyed();
    }

    private static void ask(Activity activity, UpdateInfo info, String local) {
        if (gone(activity)) return;
        busy = true;
        new AlertDialog.Builder(activity)
                .setTitle(R.string.iso_update_title)
                .setMessage(activity.getString(R.string.iso_update_message, info.tag, local))
                .setCancelable(false)
                .setPositiveButton(R.string.iso_yes, (d, w) -> download(activity, info))
                .setNegativeButton(R.string.iso_no, (d, w) -> {
                    busy = false;
                    activity.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                            .edit().putLong(KEY_NEXT_CHECK,
                                    System.currentTimeMillis() + ASK_AGAIN_MS).apply();
                })
                .show();
    }

    // ----- downloading -----

    private static void download(Activity activity, UpdateInfo info) {
        File dir = new File(activity.getCacheDir(), "updates");
        if (!dir.isDirectory() && !dir.mkdirs()) {
            fail(activity, "cannot create the download folder");
            return;
        }
        File target = new File(dir, APK_NAME);
        File temp = new File(dir, APK_NAME + ".part");

        ProgressBar bar = new ProgressBar(activity, null, android.R.attr.progressBarStyleHorizontal);
        bar.setIndeterminate(true);
        TextView text = new TextView(activity);
        text.setText(R.string.iso_update_downloading);
        LinearLayout box = new LinearLayout(activity);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (20 * activity.getResources().getDisplayMetrics().density);
        box.setPadding(pad, pad, pad, pad);
        box.addView(text);
        box.addView(bar);

        AtomicBoolean cancelled = new AtomicBoolean(false);
        AlertDialog progress = new AlertDialog.Builder(activity)
                .setTitle(R.string.iso_update_title)
                .setView(box)
                .setCancelable(false)
                .setNegativeButton(R.string.iso_cancel, (d, w) -> {
                    cancelled.set(true);
                    busy = false;
                })
                .show();

        Thread t = new Thread(() -> {
            Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND);
            try {
                long total = fetch(info.apkUrl, temp, cancelled, (done, all) -> {
                    if (all > 0) {
                        activity.runOnUiThread(() -> {
                            bar.setIndeterminate(false);
                            bar.setMax(100);
                            bar.setProgress((int) (done * 100 / all));
                        });
                    }
                });
                if (cancelled.get()) {
                    temp.delete();
                    return;
                }
                if (total <= 0) throw new IOException("empty download");
                if (target.exists() && !target.delete()) throw new IOException("cannot replace old file");
                if (!temp.renameTo(target)) throw new IOException("cannot save the file");
                String problem = check(activity, target);
                activity.runOnUiThread(() -> {
                    progress.dismiss();
                    busy = false;
                    if (problem != null) {
                        target.delete();
                        fail(activity, problem);
                    } else {
                        install(activity, target);
                    }
                });
            } catch (Exception e) {
                temp.delete();
                activity.runOnUiThread(() -> {
                    progress.dismiss();
                    busy = false;
                    fail(activity, String.valueOf(e.getMessage()));
                });
            }
        }, "update-download");
        t.setDaemon(true);
        t.start();
    }

    private interface Progress {
        void report(long done, long total);
    }

    /** Downloads to {@code out}; returns the number of bytes written (an incomplete file throws). */
    private static long fetch(String address, File out, AtomicBoolean cancelled, Progress progress)
            throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(address).openConnection();
        c.setConnectTimeout(TIMEOUT_MS);
        c.setReadTimeout(30_000);
        c.setRequestProperty("User-Agent", "IsomerizationCalculation");
        try {
            if (c.getResponseCode() != 200) throw new IOException("HTTP " + c.getResponseCode());
            long all = c.getContentLengthLong();
            long done = 0;
            try (InputStream in = c.getInputStream(); OutputStream o = new FileOutputStream(out)) {
                byte[] buf = new byte[16384];
                int n;
                long lastReport = 0;
                while (!cancelled.get() && (n = in.read(buf)) > 0) {
                    o.write(buf, 0, n);
                    done += n;
                    long now = System.currentTimeMillis();
                    if (now - lastReport > 250) {
                        lastReport = now;
                        progress.report(done, all);
                    }
                }
            }
            if (!cancelled.get() && all > 0 && done != all) throw new IOException("incomplete download");
            return done;
        } finally {
            c.disconnect();
        }
    }

    /** Null when the file is this app and a newer version; otherwise what is wrong with it. */
    private static String check(Context ctx, File apk) {
        PackageManager pm = ctx.getPackageManager();
        PackageInfo info = pm.getPackageArchiveInfo(apk.getAbsolutePath(), 0);
        if (info == null) return ctx.getString(R.string.iso_update_bad_file);
        if (!ctx.getPackageName().equals(info.packageName)) {
            return ctx.getString(R.string.iso_update_bad_file);
        }
        try {
            if (!VersionCompare.isNewer(info.versionName, localVersion(ctx))) {
                return ctx.getString(R.string.iso_update_not_newer);
            }
        } catch (PackageManager.NameNotFoundException e) {
            return String.valueOf(e.getMessage());
        }
        return null;
    }

    // ----- installing -----

    private static void install(Activity activity, File apk) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                && !activity.getPackageManager().canRequestPackageInstalls()) {
            pendingApk = apk;
            new AlertDialog.Builder(activity)
                    .setTitle(R.string.iso_update_title)
                    .setMessage(R.string.iso_update_permission)
                    .setCancelable(false)
                    .setPositiveButton(R.string.iso_update_open_settings, (d, w) ->
                            activity.startActivity(new Intent(
                                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                    Uri.parse("package:" + activity.getPackageName()))))
                    .setNegativeButton(R.string.iso_cancel, (d, w) -> pendingApk = null)
                    .show();
            return;
        }
        try {
            Uri uri = FileProvider.getUriForFile(activity,
                    activity.getPackageName() + ".updatefileprovider", apk);
            Intent i = new Intent(Intent.ACTION_VIEW)
                    .setDataAndType(uri, "application/vnd.android.package-archive")
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            activity.startActivity(i);
        } catch (Exception e) {
            fail(activity, String.valueOf(e.getMessage()));
        }
    }

    /** Called when the app returns to the front: continue after the permission screen. */
    static void resumePendingInstall(Activity activity) {
        File apk = pendingApk;
        if (apk == null || !apk.isFile()) {
            pendingApk = null;
            return;
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O
                || activity.getPackageManager().canRequestPackageInstalls()) {
            pendingApk = null;
            install(activity, apk);
        }
    }

    private static void fail(Context ctx, String why) {
        Toast.makeText(ctx, ctx.getString(R.string.iso_update_failed, why), Toast.LENGTH_LONG).show();
    }
}
