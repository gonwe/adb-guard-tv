package io.github.adbguard.tv;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public final class BootReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        if (!Intent.ACTION_BOOT_COMPLETED.equals(i.getAction())) return;
        State.record(c, "收到开机广播；自动恢复=" + State.enabled(c));
        if (!State.enabled(c)) return;
        if (!State.supported() || !State.permitted(c)) {
            State.record(c, "开机：系统版本不支持或缺少授权"); return;
        }
        try { c.startService(new Intent(c, GuardService.class).setAction(GuardService.BOOT)); }
        catch (RuntimeException e) { State.record(c, "启动服务失败：" + e.getClass().getSimpleName()); }
    }
}
