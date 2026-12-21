package app.threadripper.extension.youtube;

/** A recent drop in playable time, not a small buffer by itself, signals starvation. */
final class PlaybackBuffer {
    // Allow one missed one-second sample, as in the Bilibili port. Never use
    // stale buffer readings to shorten the path verification window.
    private static final long SAMPLE_MS = 1000;
    private static final long FRESH_MS = 2 * SAMPLE_MS;
    private long previousMs = -1;
    private long sampledAt;
    private long urgentUntil;

    synchronized void sample(long now, long bufferedMs, float speed) {
        if (bufferedMs < 0 || !(speed > 0) || !Float.isFinite(speed)) {
            reset();
            return;
        }
        long elapsed = now - sampledAt;
        long consumed = previousMs - bufferedMs;
        if (previousMs < 0 || elapsed < 0 || elapsed >= FRESH_MS || bufferedMs > PathHealth.NORMAL_WAIT_MS * speed
                || consumed < 0 || consumed > (elapsed + SAMPLE_MS) * speed) {
            // A refill, new player or abrupt seek invalidates the old deadline.
            urgentUntil = 0;
        } else if (consumed > 0) {
            // Once empty it can't shrink further. Still require fresh readings and a pending read.
            urgentUntil = now + (bufferedMs == 0 ? PathHealth.NORMAL_WAIT_MS : FRESH_MS);
        }
        sampledAt = now;
        previousMs = bufferedMs;
    }

    /** Media3 distinguishes buffer depletion from a first start or a user seek. */
    synchronized void rebuffer(long now, long bufferedMs) {
        sampledAt = now;
        previousMs = bufferedMs;
        urgentUntil = now + FRESH_MS;
    }

    synchronized void reset() {
        previousMs = -1;
        urgentUntil = 0;
    }

    synchronized boolean atRisk(long now) {
        return now >= sampledAt && now - sampledAt < FRESH_MS && now < urgentUntil;
    }
}
