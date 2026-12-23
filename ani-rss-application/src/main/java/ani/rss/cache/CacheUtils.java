package ani.rss.cache;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.github.benmanes.caffeine.cache.Expiry;
import lombok.extern.slf4j.Slf4j;

import java.util.Objects;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * 基于 Caffeine 的本地内存缓存工具（支持逐条 TTL、原子操作与安全缓存隔离）
 */
@Slf4j
public class CacheUtils {

    private static final long DEFAULT_MAX_SIZE = 1024L * 8;
    private static final long SECURITY_MAX_SIZE = 1024L * 4;
    private static final long MAX_TTL_MS = Long.MAX_VALUE / 1_000_000L;

    /**
     * 通用业务缓存池（剧集元数据、提醒去重、代理列表等）
     */
    private static final TtlCache DEFAULT_CACHE = new TtlCache(DEFAULT_MAX_SIZE);

    /**
     * 安全敏感缓存池（登录限流计数、Passkey 一次性 Challenge），避免被普通业务缓存驱逐
     */
    private static final TtlCache SECURITY_CACHE = new TtlCache(SECURITY_MAX_SIZE);

    /**
     * 获取安全敏感专用缓存池
     */
    public static TtlCache security() {
        return SECURITY_CACHE;
    }

    /**
     * 创建独立的 Caffeine TTL 缓存实例
     */
    public static TtlCache newCache(long maxSize) {
        return new TtlCache(maxSize);
    }

    public static <V> V get(Object key) {
        return DEFAULT_CACHE.get(key);
    }

    public static <V> V get(Object key, Supplier<V> loader, long timeout) {
        return DEFAULT_CACHE.get(key, loader, timeout);
    }

    public static void put(Object key, Object object) {
        DEFAULT_CACHE.put(key, object);
    }

    public static void put(Object key, Object object, long timeout) {
        DEFAULT_CACHE.put(key, object, timeout);
    }

    public static boolean containsKey(Object key) {
        return DEFAULT_CACHE.containsKey(key);
    }

    public static void remove(Object key) {
        DEFAULT_CACHE.remove(key);
    }

    public static <V> V take(Object key) {
        return DEFAULT_CACHE.take(key);
    }

    public static <V> V compute(Object key, Function<V, V> remappingFunction, long timeout) {
        return DEFAULT_CACHE.compute(key, remappingFunction, timeout);
    }

    /**
     * 支持逐条自定义 TTL 与原子复合操作的 Caffeine 缓存封装
     */
    public static final class TtlCache {

        private final Cache<Object, CacheEntry> cache;

        private TtlCache(long maxSize) {
            this.cache = Caffeine.newBuilder()
                    .maximumSize(maxSize)
                    .expireAfter(new Expiry<Object, CacheEntry>() {
                        @Override
                        public long expireAfterCreate(Object key, CacheEntry entry, long currentTime) {
                            return entry.ttlNanos();
                        }

                        @Override
                        public long expireAfterUpdate(Object key, CacheEntry entry, long currentTime,
                                                      long currentDuration) {
                            return entry.ttlNanos();
                        }

                        @Override
                        public long expireAfterRead(Object key, CacheEntry entry, long currentTime,
                                                    long currentDuration) {
                            return currentDuration;
                        }
                    })
                    .build();
        }

        @SuppressWarnings("unchecked")
        public <V> V get(Object key) {
            if (Objects.isNull(key)) {
                return null;
            }
            log.debug("get key [{}]", key);
            CacheEntry entry = cache.getIfPresent(key);
            return Objects.nonNull(entry) ? (V) entry.value() : null;
        }

        /**
         * 原子按需加载（防并发缓存击穿）；loader 返回 null 时不写入缓存
         */
        @SuppressWarnings("unchecked")
        public <V> V get(Object key, Supplier<V> loader, long timeout) {
            if (Objects.isNull(key)) {
                return null;
            }
            CacheEntry entry = cache.asMap().computeIfAbsent(key, k -> {
                V loaded = loader.get();
                return Objects.nonNull(loaded) ? CacheEntry.of(loaded, timeout) : null;
            });
            return Objects.nonNull(entry) ? (V) entry.value() : null;
        }

        public void put(Object key, Object object) {
            put(key, object, 0L);
        }

        public void put(Object key, Object object, long timeout) {
            if (Objects.isNull(key)) {
                return;
            }
            if (Objects.isNull(object)) {
                cache.invalidate(key);
                return;
            }
            log.debug("put key [{}] timeout [{}]", key, timeout);
            cache.put(key, CacheEntry.of(object, timeout));
        }

        public boolean containsKey(Object key) {
            if (Objects.isNull(key)) {
                return false;
            }
            log.debug("contains key [{}]", key);
            return Objects.nonNull(cache.getIfPresent(key));
        }

        public void remove(Object key) {
            if (Objects.isNull(key)) {
                return;
            }
            log.debug("remove key [{}]", key);
            cache.invalidate(key);
        }

        /**
         * 原子取出并移除指定 key（适用于一次性 Challenge 等消费场景）
         */
        @SuppressWarnings("unchecked")
        public <V> V take(Object key) {
            if (Objects.isNull(key)) {
                return null;
            }
            log.debug("take key [{}]", key);
            CacheEntry entry = cache.asMap().remove(key);
            return Objects.nonNull(entry) ? (V) entry.value() : null;
        }

        /**
         * 原子读改写并刷新过期时间；remappingFunction 返回 null 时移除该 key
         */
        @SuppressWarnings("unchecked")
        public <V> V compute(Object key, Function<V, V> remappingFunction, long timeout) {
            if (Objects.isNull(key)) {
                return null;
            }
            CacheEntry updated = cache.asMap().compute(key, (k, existing) -> {
                V current = Objects.nonNull(existing) ? (V) existing.value() : null;
                V next = remappingFunction.apply(current);
                return Objects.nonNull(next) ? CacheEntry.of(next, timeout) : null;
            });
            return Objects.nonNull(updated) ? (V) updated.value() : null;
        }
    }

    private record CacheEntry(Object value, long ttlNanos) {
        static CacheEntry of(Object value, long timeoutMs) {
            if (timeoutMs <= 0) {
                return new CacheEntry(value, Long.MAX_VALUE);
            }
            long nanos = timeoutMs >= MAX_TTL_MS
                    ? Long.MAX_VALUE
                    : TimeUnit.MILLISECONDS.toNanos(timeoutMs);
            return new CacheEntry(value, nanos);
        }
    }
}
