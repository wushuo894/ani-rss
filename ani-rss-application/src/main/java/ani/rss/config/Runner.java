package ani.rss.config;

import ani.rss.commons.ExceptionUtils;
import ani.rss.commons.MavenUtils;
import ani.rss.service.BackupService;
import ani.rss.service.PluginService;
import ani.rss.service.TaskService;
import ani.rss.util.other.AniUtil;
import ani.rss.util.other.ConfigUtil;
import cn.hutool.core.net.NetUtil;
import cn.hutool.core.util.RuntimeUtil;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.NonNull;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.net.InetSocketAddress;
import java.util.concurrent.Executors;

@Slf4j
@Component
public class Runner implements ApplicationRunner {

    @Resource
    private BackupService backupService;

    @Resource
    private TaskService taskService;

    @Value("${server.port}")
    private String port;

    @Override
    public void run(@NonNull ApplicationArguments args) {
        try {
            PluginService.loadPlugins();
            ConfigUtil.load();
            AniUtil.load();
            taskService.start();

            String version = MavenUtils.getVersion();
            log.info("version {}", version);

            // 使用虚拟线程异步执行启动备份，避免磁盘压缩 I/O 阻塞主启动流程，并确保在 AniUtil.load() 之后执行
            Thread.ofVirtual()
                    .name("ani-rss-startup-backup")
                    .start(() -> {
                        try {
                            backupService.backup();
                        } catch (Exception e) {
                            log.error("启动自动备份异常: {}", ExceptionUtils.getMessage(e), e);
                        }
                    });

            // 使用虚拟线程并发探测本机监听地址并输出日志，避免多虚拟网卡环境阻塞启动
            int serverPort = Integer.parseInt(port);
            Thread.ofVirtual()
                    .name("ani-rss-startup-ip-probe")
                    .start(() -> {
                        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
                            for (String ip : NetUtil.localIpv4s()) {
                                executor.submit(() -> {
                                    InetSocketAddress inetSocketAddress = new InetSocketAddress(ip, serverPort);
                                    if (NetUtil.isOpen(inetSocketAddress, 100)) {
                                        log.info("http://{}:{}", ip, serverPort);
                                    }
                                });
                            }
                        } catch (Exception e) {
                            log.debug("探测本机监听地址失败: {}", e.getMessage());
                        }
                    });
        } catch (Exception e) {
            String message = ExceptionUtils.getMessage(e);
            log.error(message, e);
            System.exit(1);
        }
        RuntimeUtil.addShutdownHook(() -> log.info("程序退出..."));
    }
}
