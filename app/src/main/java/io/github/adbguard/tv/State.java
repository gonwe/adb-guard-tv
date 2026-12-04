package io.github.adbguard.tv;

import android.Manifest;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;
import android.provider.Settings;
import android.util.Log;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

final class State {
    static final String TAG = "AdbGuard";
    static final String PREF = "guard";
    static SharedPreferences prefs(Context c) { return c.getSharedPreferences(PREF, Context.MODE_PRIVATE); }
    static boolean enabled(Context c) { return prefs(c).getBoolean("enabled", false); }
    static boolean permitted(Context c) { return c.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) == PackageManager.PERMISSION_GRANTED; }
    static boolean supported() { return Build.VERSION.SDK_INT >= 23 && Build.VERSION.SDK_INT <= 29; }
    static int adb(Context c) { return Settings.Global.getInt(c.getContentResolver(), Settings.Global.ADB_ENABLED, -1); }
    static void setAdb(Context c, int value) {
        if (!Settings.Global.putInt(c.getContentResolver(), Settings.Global.ADB_ENABLED, value)) {
            throw new IllegalStateException("系统拒绝写入 adb_enabled");
        }
    }
    static boolean portOpen() {
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress("127.0.0.1", 5555), 1200);
            return true;
        } catch (Exception ignored) { return false; }
    }
    static synchronized void record(Context c, String msg) {
        String now = new SimpleDateFormat("MM-dd HH:mm:ss", Locale.US).format(new Date());
        String line = now + "  " + msg;
        String old = prefs(c).getString("log", "");
        String[] lines = (line + "\n" + old).split("\n");
        StringBuilder log = new StringBuilder();
        for (int i = 0; i < Math.min(12, lines.length); i++) log.append(lines[i]).append('\n');
        prefs(c).edit().putString("last", line).putString("log", log.toString()).apply();
        Log.i(TAG, msg);
    }
}
