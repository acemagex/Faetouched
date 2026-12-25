package net.faetouched.fixes.fix.unium;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

class DiscSourceTest {

    /**
     * Unium builds previews on several threads. A second private provider would lay the same chunks out anew, without the
     * layouts the first one gave, and the crowns of neighbouring previews would not meet.
     */
    @Test
    void threadsThatAskTogetherShareOnePrivateProvider() throws Exception {
        final int threads = 6;
        final ResourceLocation dim = ResourceLocation.withDefaultNamespace("overworld");
        final ExecutorService pool = Executors.newFixedThreadPool(threads);
        int most = 0;
        try {
            for (int round = 0; round < 2000; round++) {
                DiscSource.clear();
                final Set<Object> given = Collections.synchronizedSet(Collections.newSetFromMap(new IdentityHashMap<>()));
                final CyclicBarrier together = new CyclicBarrier(threads + 1);
                for (int t = 0; t < threads; t++) {
                    pool.execute(() -> {
                        try {
                            together.await(10, TimeUnit.SECONDS);
                            given.add(DiscSource.privateProvider(null, dim, 1L));
                            together.await(10, TimeUnit.SECONDS);
                        } catch (Exception e) {
                            given.add(e);
                            given.add(new Object());
                        }
                    });
                }
                together.await(10, TimeUnit.SECONDS);
                together.await(10, TimeUnit.SECONDS);
                most = Math.max(most, given.size());
            }
        } finally {
            pool.shutdownNow();
            DiscSource.clear();
        }
        assertEquals(1, most, "private providers handed out in one round");
    }
}
