package app.threadripper.extension.youtube;

import static org.junit.Assert.*;
import org.junit.Test;

public class PathHealthTest {
    private static final long SECOND = 1_000_000_000L;
    private final PathHealth path = new PathHealth();

    @Test public void idleDoesNotProbe() {
        assertFalse(path.probe(300 * SECOND));
        assertFalse(path.failed(500 * SECOND));
    }

    @Test public void sustainedSilenceNeedsFailedProbe() {
        path.sent(SECOND);
        path.sent(3 * SECOND);
        assertFalse(path.probe(5 * SECOND - 1));
        assertFalse(path.failed(60 * SECOND));
        assertTrue(path.probe(5 * SECOND));
        assertFalse(path.probe(6 * SECOND));
        assertFalse(path.failed(9 * SECOND - 1));
        assertTrue(path.failed(9 * SECOND));
    }

    @Test public void responseCancelsProbeAndRestartsWindow() {
        path.sent(SECOND);
        assertTrue(path.probe(5 * SECOND));
        path.answered();
        path.sent(8 * SECOND);
        assertFalse(path.failed(10 * SECOND));
        assertFalse(path.probe(10 * SECOND));
        assertTrue(path.probe(12 * SECOND));
    }
}
