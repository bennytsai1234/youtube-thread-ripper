package app.threadripper.extension.youtube;

/** Only outstanding app traffic can trigger a probe. A verified reply cancels it. */
final class PathHealth {
    // Same silence and recovery windows as Douyin WARP 0.3.0.
    private static final long PROBE_NS = 4_000_000_000L;
    private volatile long waitingSince;
    private volatile long probingSince;

    void sent(long now) {
        if (waitingSince == 0) waitingSince = now;
    }

    synchronized void answered() {
        waitingSince = 0;
        probingSince = 0;
    }

    synchronized boolean probe(long now) {
        if (waitingSince == 0 || probingSince != 0 || now - waitingSince < PROBE_NS) return false;
        probingSince = now;
        return true;
    }

    boolean failed(long now) {
        long probe = probingSince;
        return probe != 0 && waitingSince != 0 && now - probe >= PROBE_NS;
    }
}
