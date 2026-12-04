package io.github.adbguard.tv;

import android.accessibilityservice.AccessibilityService;
import android.content.Intent;
import android.view.accessibility.AccessibilityEvent;

/** Optional, explicitly enabled system binding. Never reads window content or handles UI events. */
public final class GuardAccessibilityService extends AccessibilityService {
    @Override protected void onServiceConnected() {
        super.onServiceConnected();
        State.record(this, "系统已绑定自启辅助；自动恢复=" + State.enabled(this));
        if (!State.enabled(this) || !State.supported() || !State.permitted(this)) return;
        try {
            startService(new Intent(this, GuardService.class).setAction(GuardService.BOOT));
        } catch (RuntimeException e) {
            State.record(this, "自启辅助启动失败：" + e.getClass().getSimpleName());
        }
    }
    @Override public void onAccessibilityEvent(AccessibilityEvent event) { }
    @Override public void onInterrupt() { }
}
