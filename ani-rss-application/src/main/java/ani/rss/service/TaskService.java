package ani.rss.service;

import ani.rss.task.BaseTask;
import ani.rss.task.BgmTask;
import ani.rss.task.RenameTask;
import ani.rss.task.RssTask;
import cn.hutool.core.text.NamingCase;
import cn.hutool.extra.spring.SpringUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

@Slf4j
@Service
public class TaskService {
    private static final long STOP_TIMEOUT_SECONDS = 15;

    public static final AtomicBoolean LOOP = new AtomicBoolean(false);

    private ExecutorService executor;
    private final List<Future<?>> futures = new ArrayList<>();

    public synchronized void stop() {
        LOOP.set(false);
        for (Future<?> future : futures) {
            future.cancel(true);
        }
        if (executor != null) {
            executor.shutdownNow();
            try {
                // 为停机设置明确超时上限，避免阻塞 I/O 导致停机永久挂起
                if (!executor.awaitTermination(STOP_TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
                    log.warn("部分后台任务在 {} 秒内未完全退出", STOP_TIMEOUT_SECONDS);
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                log.warn("等待后台任务停止时被中断");
            } finally {
                executor = null;
            }
        }
        futures.clear();
    }

    public synchronized void restart() {
        stop();
        start();
    }

    public synchronized void start() {
        if (LOOP.get() && executor != null && !executor.isShutdown()) {
            log.warn("任务已经在运行中");
            return;
        }
        LOOP.set(true);

        List<Class<? extends BaseTask>> classList = List.of(RenameTask.class, RssTask.class, BgmTask.class);
        // 使用 Java 25 虚拟线程执行后台任务，减少平台线程常驻开销
        executor = Executors.newThreadPerTaskExecutor(Thread.ofVirtual().name("ani-rss-task-", 0).factory());
        futures.clear();

        for (Class<? extends BaseTask> aClass : classList) {
            BaseTask task = SpringUtil.getBean(aClass);
            String threadName = NamingCase.toKebabCase(aClass.getSimpleName());
            futures.add(executor.submit(() -> task.run(threadName, LOOP)));
        }
    }
}
