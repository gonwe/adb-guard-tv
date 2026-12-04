package io.github.adbguard.tv;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.provider.Settings;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class MainActivity extends Activity {
    private final Handler handler = new Handler();
    private final ExecutorService probe = Executors.newSingleThreadExecutor();
    private TextView status, history;
    private Button toggle, test;
    private boolean visible, probing;
    private final Runnable refresh = new Runnable() { public void run() {
        if (!visible) return;
        update(); handler.postDelayed(this, 3000);
    }};
    private int dp(int n) { return (int)(n * getResources().getDisplayMetrics().density + 0.5f); }
    private TextView text(String s, int sp, int color) {
        TextView v = new TextView(this); v.setText(s); v.setTextSize(sp); v.setTextColor(color); return v;
    }
    @Override public void onCreate(Bundle saved) {
        super.onCreate(saved);
        ScrollView scroll = new ScrollView(this); scroll.setFillViewport(true);
        LinearLayout root = new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(36),dp(26),dp(36),dp(26)); root.setBackgroundColor(Color.rgb(15,23,36));
        scroll.addView(root); setContentView(scroll);
        TextView title = text("ADB 守护",32,Color.WHITE); title.setTypeface(null,Typeface.BOLD); root.addView(title);
        root.addView(text("Android TV  ·  开机恢复  ·  不接管桌面",16,0xff9eacc0));
        root.addView(text("作者：gonwe  ·  github.com/gonwe/adb-guard-tv",14,0xff9eacc0));
        status = text("正在检查…",20,0xffe3edf7); status.setPadding(0,dp(18),0,dp(16)); root.addView(status);
        LinearLayout buttons = new LinearLayout(this); buttons.setOrientation(LinearLayout.HORIZONTAL); buttons.setGravity(Gravity.START);
        toggle = new Button(this); test = new Button(this); Button close = new Button(this); close.setText("返回电视");
        buttons.addView(toggle,new LinearLayout.LayoutParams(0,dp(58),1));
        buttons.addView(test,new LinearLayout.LayoutParams(0,dp(58),1));
        buttons.addView(close,new LinearLayout.LayoutParams(0,dp(58),1)); root.addView(buttons);
        toggle.setOnClickListener(v -> {
            if (State.enabled(this)) {
                State.prefs(this).edit().putBoolean("enabled",false).commit();
                startService(new Intent(this,GuardService.class).setAction(GuardService.STOP));
                State.record(this,"用户关闭自动恢复；不主动关闭当前 ADB");
            } else if (State.supported() && State.permitted(this)) {
                State.prefs(this).edit().putBoolean("enabled",true).commit();
                startService(new Intent(this,GuardService.class).setAction(GuardService.START));
            }
            update();
        });
        test.setText("手动恢复测试");
        test.setOnClickListener(v -> { if (State.permitted(this) && State.supported()) startService(new Intent(this,GuardService.class).setAction(GuardService.TEST)); update(); });
        close.setOnClickListener(v -> finish());
        TextView note = text("启用后，开机与亮屏时检查本机 5555 端口。异常时最多尝试 3 次；可能短暂断开现有 ADB。\n请保留遥控器，并仅在可信局域网使用。关闭自动恢复不会主动关闭系统调试。",15,0xffb4c1d1);
        note.setPadding(0,dp(12),0,dp(16)); root.addView(note);
        Button assist = new Button(this); assist.setText("打开系统无障碍设置（可选自启辅助）");
        assist.setOnClickListener(v -> {
            try { startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)); }
            catch (RuntimeException e) { State.record(this,"本机无障碍设置页面不可用"); update(); }
        });
        root.addView(assist);
        root.addView(text("自启辅助：由系统绑定，仅启动守护，不读取屏幕或操作界面。启用后仍需开启自动恢复。",15,0xffb4c1d1));
        root.addView(text("最近运行记录",19,0xff9ac4ff));
        history = text("暂无",15,0xffcad5e1); history.setTextIsSelectable(false); root.addView(history);
        toggle.requestFocus();
    }
    private void update() {
        boolean permitted = State.permitted(this), supported = State.supported(), enabled = State.enabled(this);
        toggle.setText(enabled ? "关闭自动恢复" : "开启自动恢复");
        toggle.setEnabled(enabled || (permitted && supported)); test.setEnabled(permitted && supported);
        history.setText(State.prefs(this).getString("log","暂无记录"));
        if (probing) return; probing = true;
        probe.execute(() -> {
            boolean port = State.portOpen();
            int adb = -1; try { adb = State.adb(this); } catch (RuntimeException ignored) {}
            final int value = adb;
            runOnUiThread(() -> {
                probing = false; if (!visible) return;
                status.setText(Build.MODEL + "  ·  Android " + Build.VERSION.RELEASE + "\n" +
                    "自动恢复：" + (State.enabled(this)?"开启":"关闭") + "    授权：" + (State.permitted(this)?"已授权":"未授权") + "\n" +
                    "ADB 开关：" + (value == 1 ? "开启" : value == 0 ? "关闭" : "未知") + "    本机 5555：" + (port?"可连接":"不可连接") +
                    (!State.supported()?"\n此版本仅支持 Android 6–10。":!State.permitted(this)?"\n请先在电脑执行 README 中的 pm grant 命令。":""));
            });
        });
    }
    @Override protected void onResume() { super.onResume(); visible = true; if (State.enabled(this) && State.permitted(this) && State.supported()) startService(new Intent(this,GuardService.class).setAction(GuardService.START)); handler.removeCallbacks(refresh); handler.post(refresh); }
    @Override protected void onPause() { visible = false; handler.removeCallbacks(refresh); super.onPause(); }
    @Override protected void onDestroy() { probe.shutdown(); super.onDestroy(); }
}
