package app.threadripper.extension.youtube;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Collections;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

public class SessionTest {
    @Test(timeout = 5000)
    public void laterSuccessCannotHideARejectedFirstChunk() throws Exception {
        FakeCronet net = new FakeCronet();
        Session session = new Session(net, FakeCronet.URL, Collections.emptyMap(), 0, 2 << 20, Config.get());
        FutureTask<Boolean> opening = new FutureTask<>(session::open);
        new Thread(opening).start();
        try {
            FakeCronet.Request first = net.next();
            FakeCronet.Request second = net.next();
            second.respond(200);
            first.respond(403);
            assertFalse("the app must handle this range", opening.get(2, TimeUnit.SECONDS));
            assertTrue(second.cancelled);
        } finally {
            session.close();
            opening.cancel(true);
        }
    }
}
