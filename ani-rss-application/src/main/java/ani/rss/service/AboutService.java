package ani.rss.service;

import ani.rss.commons.MavenUtils;
import ani.rss.entity.About;
import ani.rss.entity.GitInfo;
import ani.rss.entity.JvmInfo;
import cn.hutool.core.thread.ThreadUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.info.GitProperties;
import org.springframework.stereotype.Service;

import java.lang.management.*;
import java.nio.charset.Charset;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

@Slf4j
@Service
@RequiredArgsConstructor
public class AboutService {

    private final GitProperties gitProperties;

    /**
     * 读取本地运行版本和构建信息。
     */
    public About about() {
        return new About()
                .setVersion(MavenUtils.getVersion())
                .setGitInfo(getGitInfo());
    }

    /**
     * 将构建时记录的 Git 信息转为对外字段。
     */
    private GitInfo getGitInfo() {
        return new GitInfo()
                .setBranch(gitProperties.getBranch())
                .setShortCommitId(gitProperties.getShortCommitId())
                .setCommitId(gitProperties.getCommitId());
    }

    /**
     * 收集 JVM、操作系统及垃圾回收诊断信息。
     */
    public JvmInfo jvm() {
        RuntimeMXBean runtimeMXBean = ManagementFactory.getRuntimeMXBean();
        MemoryMXBean memoryMXBean = ManagementFactory.getMemoryMXBean();
        ThreadMXBean threadMXBean = ManagementFactory.getThreadMXBean();
        MemoryUsage heapUsage = memoryMXBean.getHeapMemoryUsage();
        MemoryUsage nonHeapUsage = memoryMXBean.getNonHeapMemoryUsage();

        List<JvmInfo.GcInfo> gcList = ManagementFactory.getGarbageCollectorMXBeans()
                .stream()
                .map(gc -> new JvmInfo.GcInfo()
                        .setName(gc.getName())
                        .setCollectionCount(gc.getCollectionCount())
                        .setCollectionTime(gc.getCollectionTime()))
                .toList();

        List<String> sanitizedArgs = runtimeMXBean.getInputArguments()
                .stream()
                .map(AboutService::sanitizeJvmArg)
                .toList();

        return new JvmInfo()
                .setJavaVersion(System.getProperty("java.version", ""))
                .setJavaVendor(System.getProperty("java.vendor", ""))
                .setVmName(System.getProperty("java.vm.name", ""))
                .setVmVersion(System.getProperty("java.vm.version", ""))
                .setOsName(System.getProperty("os.name", ""))
                .setOsVersion(System.getProperty("os.version", ""))
                .setOsArch(System.getProperty("os.arch", ""))
                .setAvailableProcessors(Runtime.getRuntime().availableProcessors())
                .setTimezone(TimeZone.getDefault().getID())
                .setFileEncoding(Charset.defaultCharset().name())
                .setUptime(runtimeMXBean.getUptime())
                .setStartTime(runtimeMXBean.getStartTime())
                .setHeapUsed(heapUsage.getUsed())
                .setHeapCommitted(heapUsage.getCommitted())
                .setHeapMax(heapUsage.getMax())
                .setNonHeapUsed(nonHeapUsage.getUsed())
                .setNonHeapCommitted(nonHeapUsage.getCommitted())
                .setNonHeapMax(nonHeapUsage.getMax())
                .setThreadCount(threadMXBean.getThreadCount())
                .setPeakThreadCount(threadMXBean.getPeakThreadCount())
                .setDaemonThreadCount(threadMXBean.getDaemonThreadCount())
                .setGcList(gcList)
                .setInputArguments(sanitizedArgs);
    }

    /**
     * 使用启动器约定的退出码触发重启。
     */
    public void restart() {
        log.info("正在重启");
        scheduleExit(0);
    }

    /**
     * 使用启动器约定的退出码关闭服务。
     */
    public void shutdown() {
        log.info("正在关闭");
        scheduleExit(1);
    }

    /**
     * 延迟退出，让接口有时间返回响应。
     */
    private void scheduleExit(int exitCode) {
        ThreadUtil.execute(() -> {
            ThreadUtil.sleep(3000);
            System.exit(exitCode);
        });
    }

    /**
     * 诊断信息中的敏感 JVM 参数只保留参数名。
     */
    private static String sanitizeJvmArg(String arg) {
        if (arg == null) {
            return "";
        }
        int eqIdx = arg.indexOf('=');
        if (eqIdx <= 0) {
            return arg;
        }
        String key = arg.substring(0, eqIdx).toLowerCase(Locale.ROOT);
        if (key.contains("pass")
                || key.contains("pwd")
                || key.contains("secret")
                || key.contains("token")
                || key.contains("key")
                || key.contains("auth")) {
            return arg.substring(0, eqIdx + 1) + "******";
        }
        return arg;
    }

}
