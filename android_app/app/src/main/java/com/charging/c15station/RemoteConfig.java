package com.charging.c15station;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/**
 * 远程配置：从仓库的 config/app_config.json 拉取最新 Token 与版本信息。
 * Token 失效时只需修改仓库中的该文件，App 下次启动（或检测到失效时）会自动更新，
 * 无需用户重新下载安装。拉取失败时静默回退到本地缓存/内置 Token。
 */
public class RemoteConfig {

    public static final String CONFIG_URL =
            "https://raw.githubusercontent.com/Breeze1733/empty-charging-stations/main/config/app_config.json";

    private static final String PREF_NAME = "remote_config_prefs";
    private static final String KEY_LAST_FETCH = "last_fetch_time";
    private static final String KEY_LATEST_VERSION_CODE = "latest_version_code";
    private static final String KEY_LATEST_VERSION_NAME = "latest_version_name";
    private static final String KEY_APK_URL = "apk_url";
    private static final String KEY_UPDATE_NOTES = "update_notes";
    private static final String KEY_FORCE_UPDATE = "force_update";

    public static class UpdateInfo {
        public int latestVersionCode;
        public String latestVersionName;
        public String apkUrl;
        public String notes;
        public boolean forceUpdate;
    }

    public interface Callback {
        void onResult(boolean success, boolean tokenChanged, UpdateInfo update);
    }

    private static SharedPreferences prefs(Context context) {
        return context.getApplicationContext().getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }

    /** 距上次成功拉取是否已超过 maxAgeMs。 */
    public static boolean isStale(Context context, long maxAgeMs) {
        long last = prefs(context).getLong(KEY_LAST_FETCH, 0L);
        return System.currentTimeMillis() - last > maxAgeMs;
    }

    /** 读取本地缓存的版本信息（可能为 null 表示从未成功拉取）。 */
    public static UpdateInfo getCachedUpdate(Context context) {
        SharedPreferences p = prefs(context);
        if (!p.contains(KEY_LATEST_VERSION_CODE)) {
            return null;
        }
        UpdateInfo info = new UpdateInfo();
        info.latestVersionCode = p.getInt(KEY_LATEST_VERSION_CODE, 0);
        info.latestVersionName = p.getString(KEY_LATEST_VERSION_NAME, "");
        info.apkUrl = p.getString(KEY_APK_URL, "");
        info.notes = p.getString(KEY_UPDATE_NOTES, "");
        info.forceUpdate = p.getBoolean(KEY_FORCE_UPDATE, false);
        return info;
    }

    /** 异步拉取远程配置；结果通过主线程回调。 */
    public static void fetchAsync(Context context, Callback callback) {
        final Context appContext = context.getApplicationContext();
        new Thread(() -> {
            boolean success = false;
            boolean tokenChanged = false;
            UpdateInfo update = null;
            try {
                String json = httpGet(CONFIG_URL + "?t=" + System.currentTimeMillis());
                JSONObject obj = new JSONObject(json);

                TokenManager tokenManager = new TokenManager(appContext);
                String remoteToken = obj.optString("token", "").trim();
                if (!remoteToken.isEmpty() && !remoteToken.equals(tokenManager.getToken())) {
                    tokenManager.saveTokenOnly(remoteToken);
                    tokenChanged = true;
                }

                update = new UpdateInfo();
                update.latestVersionCode = obj.optInt("latest_version_code", 0);
                update.latestVersionName = obj.optString("latest_version_name", "");
                update.apkUrl = obj.optString("apk_url", "");
                update.notes = obj.optString("update_notes", "");
                update.forceUpdate = obj.optBoolean("force_update", false);

                prefs(appContext).edit()
                        .putLong(KEY_LAST_FETCH, System.currentTimeMillis())
                        .putInt(KEY_LATEST_VERSION_CODE, update.latestVersionCode)
                        .putString(KEY_LATEST_VERSION_NAME, update.latestVersionName)
                        .putString(KEY_APK_URL, update.apkUrl)
                        .putString(KEY_UPDATE_NOTES, update.notes)
                        .putBoolean(KEY_FORCE_UPDATE, update.forceUpdate)
                        .apply();
                success = true;
            } catch (Exception ignored) {
                // 网络或解析失败：静默回退，继续使用本地 Token 与缓存版本信息
                update = getCachedUpdate(appContext);
            }
            final boolean fSuccess = success;
            final boolean fTokenChanged = tokenChanged;
            final UpdateInfo fUpdate = update;
            new Handler(Looper.getMainLooper()).post(() -> {
                if (callback != null) {
                    callback.onResult(fSuccess, fTokenChanged, fUpdate);
                }
            });
        }).start();
    }

    private static String httpGet(String urlStr) throws Exception {
        URL url = new URL(urlStr);
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        conn.setRequestMethod("GET");
        conn.setConnectTimeout(8000);
        conn.setReadTimeout(8000);
        conn.setRequestProperty("User-Agent", "C15ChargingMonitor");
        int code = conn.getResponseCode();
        InputStream is = (code >= 200 && code < 400) ? conn.getInputStream() : conn.getErrorStream();
        if (is == null) {
            throw new RuntimeException("HTTP " + code);
        }
        StringBuilder sb = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line);
            }
        }
        return sb.toString();
    }
}
