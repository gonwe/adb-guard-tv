package io.github.adbguard.tv;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.SystemClock;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class GuardService extends Service {
    static final String BOOT = "boot", START = "start", TEST = "test", STOP = "stop";
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    // Only touched by the main thread, except the volatile cancellation flag.
    private boolean busy, manual, window, destroyed;
    private volatile boolean cancelled;
    private int attempts;
    private long deadline;
    private boolean lastHealthy;
    private long lastWake = -60000L;
    private final Runnable tick = new Runnable() { public void run() { check(); } };
    private final BroadcastReceiver wake = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            if (!Intent.ACTION_SCREEN_ON.equals(i.getAction()) || !State.enabled(c)) return;
            long now = SystemClock.elapsedRealtime();
            if (now - lastWake < 60000 || window || busy) return;
            lastWake = now;
            begin(false, 5000, "亮屏恢复检查");
        }
    };

    @Override public void onCreate() {
        super.onCreate();
        String channel = "adb_guard";
        Notification.Builder b;
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationManager nm = (NotificationManager)getSystemService(NOTIFICATION_SERVICE);
            nm.createNotificationChannel(new NotificationChannel(channel, "ADB 守护", NotificationManager.IMPORTANCE_LOW));
            b = new Notification.Builder(this, channel);
        } else b = new Notification.Builder(this);
        PendingIntent pi = PendingIntent.getActivity(this, 0, new Intent(this, MainActivity.class), PendingIntent.FLAG_UPDATE_CURRENT);
        startForeground(5555, b.setSmallIcon(android.R.drawable.stat_notify_sync)
            .setContentTitle("ADB 守护").setContentText("开机及亮屏检查 · 点击管理")
            .setContentIntent(pi).setOngoing(true).build());
        registerReceiver(wake, new IntentFilter(Intent.ACTION_SCREEN_ON));
    }
    @Override public int onStartCommand(Intent i, int flags, int startId) {
        String action = i == null ? START : i.getAction();
        if (STOP.equals(action)) {
            cancelled = true; window = false; main.removeCallbacks(tick);
            // A running cycle must finish its finally block before service stops.
            if (!busy) stopSelf();
            return START_NOT_STICKY;
        }
        if (!State.supported() || !State.permitted(this)) {
            State.record(this, "未启动：系统版本不支持或缺少 WRITE_SECURE_SETTINGS 授权");
            stopSelf(); return START_NOT_STICKY;
        }
        if (TEST.equals(action)) {
            if (!busy) begin(true, 0, "手动恢复测试");
        } else if (State.enabled(this)) {
            if (!busy && !window) begin(false, BOOT.equals(action) ? 15000 : 5000,
                    BOOT.equals(action) ? "开机恢复检查" : "守护启动检查");
        } else if (!busy) stopSelf();
        return State.enabled(this) ? START_STICKY : START_NOT_STICKY;
    }
    private void begin(boolean isManual, long delay, String reason) {
        if (busy) return;
        cancelled = false; manual = isManual; attempts = 0; window = true; lastHealthy = false;
        deadline = SystemClock.elapsedRealtime() + RepairPolicy.WINDOW_MS;
        main.removeCallbacks(tick);
        State.record(this, reason);
        main.postDelayed(tick, delay);
    }
    private void check() {
        if (busy || destroyed || !window || cancelled) return;
        if ((!manual && !State.enabled(this)) || !State.permitted(this)) { finishWindow("守护已停用或权限已撤销"); return; }
        if (SystemClock.elapsedRealtime() >= deadline) { finishWindow(lastHealthy ? "检查窗口结束：最后检测正常" : "检查窗口结束：未确认恢复"); return; }
        busy = true;
        final int used = attempts;
        worker.execute(new Runnable() {
            @Override public void run() {
                boolean healthy = false, tried = false;
                try {
                    int setting = State.adb(GuardService.this);
                    boolean listening = State.portOpen();
                    RepairPolicy.Action action = RepairPolicy.decide(listening, setting, used);
                    if (cancelled) { /* leave existing ADB setting untouched */ }
                    else if (action == RepairPolicy.Action.HEALTHY) healthy = true;
                    else if (action == RepairPolicy.Action.EXHAUSTED) { /* handled on main */ }
                    else {
                        tried = true;
                        State.record(GuardService.this, "第 " + (used + 1) + " 次尝试：" +
                                (action == RepairPolicy.Action.CYCLE ? "5555 未监听，切换调试开关" : "开启调试开关"));
                        if (action == RepairPolicy.Action.CYCLE) {
                            // Re-enable even if interrupted. No direct property or authorization edits.
                            try { State.setAdb(GuardService.this, 0); Thread.sleep(3000); }
                            finally { State.setAdb(GuardService.this, 1); }
                        } else State.setAdb(GuardService.this, 1);
                        Thread.sleep(6000);
                        healthy = State.portOpen() && State.adb(GuardService.this) == 1;
                        State.record(GuardService.this, healthy ? "本机 5555 已恢复" : "本机 5555 仍未确认监听");
                    }
                } catch (Exception e) { State.record(GuardService.this, "检测/设置失败：" + e.getClass().getSimpleName() + " " + e.getMessage()); }
                final boolean ok = healthy, didTry = tried;
                main.post(new Runnable() { @Override public void run() { complete(ok, didTry); } });
            }
        });
    }
    private void complete(boolean healthy, boolean tried) {
        busy = false;
        if (destroyed) return;
        if (tried) attempts++;
        if (cancelled || (!manual && !State.enabled(this))) { finishWindow("守护已停用"); return; }
        if (healthy && !lastHealthy && !tried) State.record(this, "本机 5555 正常监听，无需重启 ADB");
        lastHealthy = healthy;
        if (manual && healthy) { finishWindow("手动测试成功：请在电脑验证连接"); return; }
        if (!healthy && attempts >= RepairPolicy.MAX_ATTEMPTS) { finishWindow("已达 3 次尝试上限，请用遥控器检查调试设置"); return; }
        main.postDelayed(tick, 20000);
    }
    private void finishWindow(String reason) {
        window = false; main.removeCallbacks(tick); State.record(this, reason);
        if (!State.enabled(this) || cancelled) stopSelf();
    }
    @Override public void onDestroy() {
        destroyed = true; cancelled = true; main.removeCallbacks(tick);
        unregisterReceiver(wake);
        // Do not interrupt a 0->1 cycle; allow any active task to restore adb_enabled.
        worker.shutdown(); stopForeground(true); super.onDestroy();
    }
    @Override public IBinder onBind(Intent i) { return null; }
}
