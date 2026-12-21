package app.threadripper.extension.youtube;

import java.util.function.BooleanSupplier;

/** Silence matters only after the app sent traffic. Any forwarded data cancels all checks. */
final class PathHealth {
    // Preserve Douyin WARP's 4 + 4 seconds outside an urgent, blocked playback read.
    private static final long PROBE_NS = 4_000_000_000L;
    static final long NORMAL_WAIT_MS = 2 * PROBE_NS / 1_000_000L;
    // Match verifyPath: two attempts, allowing a full second for each response.
    private static final long REPLY_NS = 1_000_000_000L;
    static final long BLOCKED_MS = 2 * REPLY_NS / 1_000_000L;
    private final BooleanSupplier urgent;
    private volatile long waitingSince;
    private long probingSince;
    private long retriedAt;

    PathHealth(BooleanSupplier urgent) {
        this.urgent = urgent;
    }

    void sent(long now) {
        if (waitingSince == 0) waitingSince = now;
    }

    synchronized void answered() {
        waitingSince = probingSince = retriedAt = 0;
    }

    synchronized boolean probe(long now) {
        if (waitingSince == 0 || now - waitingSince < 2 * REPLY_NS) return false;
        if (probingSince == 0) {
            if (now - waitingSince < PROBE_NS && !urgent.getAsBoolean()) return false;
            probingSince = now;
            return true;
        }
        if (retriedAt != 0 || now - probingSince < REPLY_NS || !urgent.getAsBoolean()) return false;
        retriedAt = now;
        return true;
    }

    synchronized boolean failed(long now) {
        if (waitingSince == 0 || probingSince == 0) return false;
        // A seek, pause or completed read during either check removes the shorter deadline.
        if (now - waitingSince >= 2 * PROBE_NS && now - probingSince >= PROBE_NS) return true;
        return retriedAt != 0 && now - retriedAt >= REPLY_NS && urgent.getAsBoolean();
    }
}
