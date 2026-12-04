package io.github.adbguard.tv;

/** Pure decision logic. No Android dependencies; host tests exercise retry limits. */
final class RepairPolicy {
    enum Action { HEALTHY, ENABLE, CYCLE, EXHAUSTED }
    static final int MAX_ATTEMPTS = 3;
    static final long WINDOW_MS = 180000L;
    static Action decide(boolean listening, int adbEnabled, int attempts) {
        if (listening && adbEnabled == 1) return Action.HEALTHY;
        if (attempts >= MAX_ATTEMPTS) return Action.EXHAUSTED;
        return adbEnabled == 1 ? Action.CYCLE : Action.ENABLE;
    }
}
