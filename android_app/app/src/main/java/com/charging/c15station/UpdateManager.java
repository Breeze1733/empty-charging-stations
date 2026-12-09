package com.charging.c15station;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.Settings;
import android.widget.ProgressBar;
import android.widget.Toast;

import androidx.core.content.FileProvider;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/**
 * 应用内更新：比较远程配置中的最新版本号，弹窗提示后在 App 内下载 APK 并调起安装。
 */
public class UpdateManager {

    public static int getCurrentVersionCode(Activity activity) {
        try {
            PackageInfo info = activity.getPackageManager().getPackageInfo(activity.getPackageName(), 0);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                return (int) info.getLongVersionCode();
            }
            return info.versionCode;
        } catch (PackageManager.NameNotFoundException e) {
            return 0;
        }
    }

    public static void showUpdateDialog(Activity activity, RemoteConfig.UpdateInfo info) {
        if (info == null || info.apkUrl == null || info.apkUrl.trim().isEmpty()) {
            return;
        }
        String title = "发现新版本 " + info.latestVersionName;
        String message = (info.notes != null && !info.notes.trim().isEmpty())
                ? info.notes
                : "有新版本可用，建议更新。";
        AlertDialog.Builder builder = new AlertDialog.Builder(activity)
                .setTitle(title)
                .setMessage(message)
                .setPositiveButton("立即更新", (dialog, which) -> startDownload(activity, info));
        if (info.forceUpdate) {
            builder.setCancelable(false);
        } else {
            builder.setNegativeButton("稍后", null);
        }
        builder.show();
    }

    private static void startDownload(Activity activity, RemoteConfig.UpdateInfo info) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                && !activity.getPackageManager().canRequestPackageInstalls()) {
            new AlertDialog.Builder(activity)
                    .setTitle("需要安装权限")
                    .setMessage("更新需要在系统设置中允许本应用安装未知来源应用，授权后请再次点击更新。")
                    .setPositiveButton("去授权", (dialog, which) -> {
                        Intent intent = new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                Uri.parse("package:" + activity.getPackageName()));
                        activity.startActivity(intent);
                    })
                    .setNegativeButton("取消", null)
                    .show();
            return;
        }

        ProgressBar progressBar = new ProgressBar(activity, null, android.R.attr.progressBarStyleHorizontal);
        progressBar.setMax(100);
        AlertDialog progressDialog = new AlertDialog.Builder(activity)
                .setTitle("正在下载更新")
                .setView(progressBar)
                .setCancelable(false)
                .create();
        progressDialog.show();

        new Thread(() -> {
            try {
                File dir = activity.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS);
                if (dir == null) {
                    dir = activity.getCacheDir();
                }
                File apkFile = new File(dir, "c15-update.apk");
                downloadFile(info.apkUrl, apkFile, percent ->
                        activity.runOnUiThread(() -> progressBar.setProgress(percent)));
                activity.runOnUiThread(() -> {
                    progressDialog.dismiss();
                    installApk(activity, apkFile);
                });
            } catch (Exception e) {
                activity.runOnUiThread(() -> {
                    progressDialog.dismiss();
                    Toast.makeText(activity, "下载失败，请稍后重试或前往 GitHub 手动下载", Toast.LENGTH_LONG).show();
                });
            }
        }).start();
    }

    private interface ProgressListener {
        void onProgress(int percent);
    }

    private static void downloadFile(String urlStr, File target, ProgressListener listener) throws Exception {
        URL url = new URL(urlStr);
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        conn.setConnectTimeout(15000);
        conn.setReadTimeout(30000);
        conn.setInstanceFollowRedirects(true);
        conn.setRequestProperty("User-Agent", "C15ChargingMonitor");
        int code = conn.getResponseCode();
        if (code < 200 || code >= 400) {
            throw new RuntimeException("HTTP " + code);
        }
        long total = conn.getContentLengthLong();
        long downloaded = 0;
        try (InputStream is = conn.getInputStream();
             FileOutputStream fos = new FileOutputStream(target)) {
            byte[] buffer = new byte[8192];
            int len;
            while ((len = is.read(buffer)) != -1) {
                fos.write(buffer, 0, len);
                downloaded += len;
                if (total > 0 && listener != null) {
                    listener.onProgress((int) (downloaded * 100 / total));
                }
            }
            fos.flush();
        }
    }

    private static void installApk(Activity activity, File apkFile) {
        Uri uri = FileProvider.getUriForFile(activity,
                activity.getPackageName() + ".fileprovider", apkFile);
        Intent intent = new Intent(Intent.ACTION_VIEW);
        intent.setDataAndType(uri, "application/vnd.android.package-archive");
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
        activity.startActivity(intent);
    }
}
