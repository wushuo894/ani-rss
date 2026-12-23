package ani.rss.handle;

import cn.hutool.core.io.FileUtil;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.junit.jupiter.api.Assertions.*;

/**
 * JsonWriter / JsonReader 原子写、并发安全与空文件容错测试
 */
class JsonFileTest {

    @TempDir
    Path tempDir;

    @Test
    void concurrentWritesProduceValidJsonWithoutTempLeak() throws Exception {
        File target = tempDir.resolve("nested/data.json").toFile();
        int threads = 12;
        int iterations = 15;
        CountDownLatch startLatch = new CountDownLatch(1);

        try (ExecutorService pool = Executors.newFixedThreadPool(threads)) {
            List<Future<?>> futures = new ArrayList<>();
            for (int t = 0; t < threads; t++) {
                int workerId = t;
                futures.add(pool.submit(() -> {
                    try {
                        startLatch.await();
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        return;
                    }
                    for (int i = 0; i < iterations; i++) {
                        JsonWriter.getInstance(target).writer(Map.of("worker", workerId, "iter", i));
                    }
                }));
            }
            startLatch.countDown();
            for (Future<?> f : futures) {
                f.get();
            }
        }

        assertTrue(target.exists());
        Map<?, ?> result = JsonReader.getInstance(target).toObject(Map.class);
        assertNotNull(result.get("worker"));
        assertNotNull(result.get("iter"));

        // 不应残留任何 .tmp 临时文件
        File[] files = target.getParentFile().listFiles();
        assertNotNull(files);
        assertEquals(1, files.length);
        assertEquals("data.json", files[0].getName());
    }

    @Test
    void readerHandlesMissingAndBlankFilesSafely() {
        // 文件不存在且 defaultValue 为 null 时，不应创建写入 "null" 的文件
        File missingList = tempDir.resolve("missing-list.json").toFile();
        assertNull(JsonReader.getInstance(missingList).toList(String.class, null));
        assertFalse(missingList.exists());

        // 文件不存在且 defaultValue 非空时，自动原子创建
        File defaultList = tempDir.resolve("sub/default-list.json").toFile();
        List<String> created = JsonReader.getInstance(defaultList).toList(String.class, List.of("a", "b"));
        assertEquals(List.of("a", "b"), created);
        assertTrue(defaultList.exists());
        assertEquals(List.of("a", "b"), JsonReader.getInstance(defaultList).toList(String.class));

        // 空文件回退默认值，不抛异常
        File blankObj = tempDir.resolve("blank-obj.json").toFile();
        FileUtil.writeUtf8String("   ", blankObj);
        Map<String, String> fallback = Map.of("k", "v");
        assertEquals(fallback, JsonReader.getInstance(blankObj).toObject(Map.class, fallback));

        File blankList = tempDir.resolve("blank-list.json").toFile();
        FileUtil.writeUtf8String("", blankList);
        assertEquals(List.of("x"), JsonReader.getInstance(blankList).toList(String.class, List.of("x")));
    }
}
