package ani.rss.cache;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

/**
 * CacheUtils（Caffeine 本地缓存）单元测试
 */
class CacheUtilsTest {

    @Test
    void basicOperationsAndNullSafety() {
        CacheUtils.TtlCache cache = CacheUtils.newCache(64);

        assertNull(cache.get(null));
        assertFalse(cache.containsKey(null));
        assertDoesNotThrow(() -> cache.put(null, "v"));
        assertDoesNotThrow(() -> cache.remove(null));
        assertNull(cache.take(null));

        cache.put("k1", "v1");
        assertTrue(cache.containsKey("k1"));
        assertEquals("v1", cache.get("k1"));

        // put null value 视为删除
        cache.put("k1", null);
        assertFalse(cache.containsKey("k1"));
        assertNull(cache.get("k1"));

        cache.put("k2", "v2");
        cache.remove("k2");
        assertNull(cache.get("k2"));
    }

    @Test
    void perEntryTtlExpiration() throws InterruptedException {
        CacheUtils.TtlCache cache = CacheUtils.newCache(64);

        cache.put("short", "s", 60);
        cache.put("long", "l", 2_000);
        cache.put("forever", "f");

        assertEquals("s", cache.get("short"));
        assertEquals("l", cache.get("long"));
        assertEquals("f", cache.get("forever"));

        Thread.sleep(100);

        assertNull(cache.get("short"));
        assertFalse(cache.containsKey("short"));
        assertEquals("l", cache.get("long"));
        assertEquals("f", cache.get("forever"));
    }

    @Test
    void atomicTakeConsumesOnlyOnceUnderConcurrency() throws Exception {
        CacheUtils.TtlCache cache = CacheUtils.newCache(64);
        cache.put("challenge-1", "secret", TimeUnit.MINUTES.toMillis(1));

        int threads = 16;
        CountDownLatch startLatch = new CountDownLatch(1);
        AtomicInteger successCount = new AtomicInteger();

        try (ExecutorService pool = Executors.newFixedThreadPool(threads)) {
            List<Future<?>> futures = new ArrayList<>();
            for (int i = 0; i < threads; i++) {
                futures.add(pool.submit(() -> {
                    try {
                        startLatch.await();
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        return;
                    }
                    String val = cache.take("challenge-1");
                    if ("secret".equals(val)) {
                        successCount.incrementAndGet();
                    }
                }));
            }
            startLatch.countDown();
            for (Future<?> f : futures) {
                f.get();
            }
        }

        assertEquals(1, successCount.get());
        assertNull(cache.get("challenge-1"));
    }

    @Test
    void atomicComputeHasNoLostUpdates() throws Exception {
        CacheUtils.TtlCache cache = CacheUtils.newCache(64);
        int threads = 10;
        int perThread = 50;
        CountDownLatch startLatch = new CountDownLatch(1);

        try (ExecutorService pool = Executors.newFixedThreadPool(threads)) {
            List<Future<?>> futures = new ArrayList<>();
            for (int i = 0; i < threads; i++) {
                futures.add(pool.submit(() -> {
                    try {
                        startLatch.await();
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        return;
                    }
                    for (int j = 0; j < perThread; j++) {
                        cache.compute("counter", (Integer cur) -> (cur == null ? 0 : cur) + 1, TimeUnit.MINUTES.toMillis(1));
                    }
                }));
            }
            startLatch.countDown();
            for (Future<?> f : futures) {
                f.get();
            }
        }

        assertEquals(threads * perThread, cache.<Integer>get("counter"));
    }

    @Test
    void singleFlightLoaderAndNullNotCached() {
        CacheUtils.TtlCache cache = CacheUtils.newCache(64);
        AtomicInteger calls = new AtomicInteger();

        String v1 = cache.get("load-key", () -> {
            calls.incrementAndGet();
            return "loaded";
        }, TimeUnit.MINUTES.toMillis(1));
        String v2 = cache.get("load-key", () -> {
            calls.incrementAndGet();
            return "loaded-2";
        }, TimeUnit.MINUTES.toMillis(1));

        assertEquals("loaded", v1);
        assertEquals("loaded", v2);
        assertEquals(1, calls.get());

        // loader 返回 null 时不缓存
        assertNull(cache.get("null-key", () -> null, TimeUnit.MINUTES.toMillis(1)));
        assertFalse(cache.containsKey("null-key"));
    }

    @Test
    void securityCacheIsIsolatedFromDefaultCache() {
        String key = "CacheUtilsTest#isolated";
        try {
            CacheUtils.put(key, "default-val", TimeUnit.MINUTES.toMillis(1));
            CacheUtils.security().put(key, "security-val", TimeUnit.MINUTES.toMillis(1));

            assertEquals("default-val", CacheUtils.get(key));
            assertEquals("security-val", CacheUtils.security().get(key));

            CacheUtils.remove(key);
            assertNull(CacheUtils.get(key));
            assertEquals("security-val", CacheUtils.security().get(key));
        } finally {
            CacheUtils.remove(key);
            CacheUtils.security().remove(key);
        }
    }
}
