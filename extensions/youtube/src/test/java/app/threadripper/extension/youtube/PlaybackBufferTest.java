package app.threadripper.extension.youtube;

import static org.junit.Assert.*;
import org.junit.Test;

public class PlaybackBufferTest {
    private final PlaybackBuffer buffer = new PlaybackBuffer();

    @Test public void estimatesWallClockTimeAtTheCurrentPlaybackSpeed() {
        buffer.sample(1000, 16000, 1);
        buffer.sample(2000, 15000, 1);
        assertFalse(buffer.atRisk(2000));
        buffer.sample(3000, 13000, 2);
        assertTrue(buffer.atRisk(3000));
        buffer.sample(4000, 12000, 1);
        assertFalse(buffer.atRisk(4000));
    }

    @Test public void startupFlatOrGrowingBufferAndStaleReadingsAreNotUrgent() {
        buffer.sample(1000, 0, 1);
        buffer.sample(2000, 0, 1);
        assertFalse(buffer.atRisk(2000));
        buffer.sample(3000, 4000, 1);
        assertFalse(buffer.atRisk(3000));
        buffer.sample(4000, 3000, 1);
        assertTrue(buffer.atRisk(4000));
        buffer.sample(5000, 3000, 1);
        buffer.sample(6000, 3000, 1);
        assertFalse(buffer.atRisk(6000));
        buffer.sample(7000, 2000, 1);
        assertFalse(buffer.atRisk(10000));
        buffer.sample(11000, 1500, 1);
        assertFalse(buffer.atRisk(11000));
    }

    @Test public void abruptJumpAndCancelledPlaybackForgetTheOldBuffer() {
        buffer.sample(1000, 30000, 1);
        buffer.sample(2000, 1500, 1);
        assertFalse(buffer.atRisk(2000));
        buffer.sample(3000, 500, 1);
        assertTrue(buffer.atRisk(3000));
        buffer.reset();
        assertFalse(buffer.atRisk(3000));
        buffer.sample(3500, 100, 1);
        assertFalse(buffer.atRisk(3500));
        buffer.sample(4000, -1, 1);
        assertFalse(buffer.atRisk(4000));
    }

    @Test public void drainingToZeroStaysUrgentOnlyWithRecentSamples() {
        buffer.sample(1000, 900, 1);
        buffer.sample(2000, 0, 1);
        for (int time = 3000; time <= 6000; time += 1000) {
            buffer.sample(time, 0, 1);
            assertTrue(buffer.atRisk(time));
        }
        assertFalse(buffer.atRisk(9000));
        buffer.sample(10000, 0, 1);
        assertFalse(buffer.atRisk(10000));
    }

    @Test public void invalidSpeedAndReplenishmentCancelTheShorterDeadline() {
        for (float speed : new float[]{0, -1, Float.NaN, Float.POSITIVE_INFINITY}) {
            buffer.sample(1000, 7000, 1);
            buffer.sample(2000, 6000, 1);
            assertTrue(buffer.atRisk(2000));
            buffer.sample(3000, 5000, speed);
            assertFalse(buffer.atRisk(3000));
        }
        buffer.sample(4000, 5000, 1);
        buffer.sample(5000, 4000, 1);
        buffer.sample(5100, 6000, 1);
        assertFalse(buffer.atRisk(5100));
    }
}
