package ani.rss.handle;

import ani.rss.commons.FileUtils;
import ani.rss.commons.GsonStatic;
import lombok.extern.slf4j.Slf4j;

import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReentrantLock;

/**
 * 线程安全的 JSON 原子写入器（按路径加锁 + 唯一临时文件 + fsync + 原子替换）
 */
@Slf4j
public class JsonWriter {

    private static final ConcurrentHashMap<Path, ReentrantLock> FILE_LOCKS = new ConcurrentHashMap<>();

    private final File jsonFile;

    private JsonWriter(File jsonFile) {
        this.jsonFile = jsonFile;
    }

    public static JsonWriter getInstance(File jsonFile) {
        return new JsonWriter(jsonFile);
    }

    public void writer(Object object) {
        Path target = jsonFile.toPath().toAbsolutePath().normalize();
        ReentrantLock lock = FILE_LOCKS.computeIfAbsent(target, k -> new ReentrantLock());
        lock.lock();
        Path temp = null;
        try {
            Path parent = target.getParent();
            if (Objects.nonNull(parent)) {
                Files.createDirectories(parent);
            }
            temp = Files.createTempFile(parent, target.getFileName() + ".", ".tmp");

            byte[] bytes = GsonStatic.toJson(object).getBytes(StandardCharsets.UTF_8);
            try (FileChannel channel = FileChannel.open(temp, StandardOpenOption.WRITE, StandardOpenOption.TRUNCATE_EXISTING)) {
                ByteBuffer buffer = ByteBuffer.wrap(bytes);
                while (buffer.hasRemaining()) {
                    channel.write(buffer);
                }
                channel.force(true);
            }

            FileUtils.move(temp, target);
            temp = null;
        } catch (IOException e) {
            throw new UncheckedIOException("写入 JSON 文件失败: " + target, e);
        } finally {
            if (Objects.nonNull(temp)) {
                try {
                    Files.deleteIfExists(temp);
                } catch (IOException e) {
                    log.warn("清理临时文件失败: {}", temp, e);
                }
            }
            lock.unlock();
        }
    }
}
