package ani.rss.config;

import ani.rss.commons.ExceptionUtils;
import ani.rss.commons.MavenUtils;
import ani.rss.download.BaseDownload;
import ani.rss.entity.PluginInfo;
import ani.rss.service.BackupService;
import ani.rss.service.PluginService;
import ani.rss.service.TaskService;
import ani.rss.util.other.AniUtil;
import ani.rss.util.other.ConfigUtil;
import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.comparator.VersionComparator;
import cn.hutool.core.io.FileUtil;
import cn.hutool.core.lang.ClassScanner;
import cn.hutool.core.lang.JarClassLoader;
import cn.hutool.core.net.NetUtil;
import cn.hutool.core.util.ReflectUtil;
import cn.hutool.core.util.RuntimeUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.extra.spring.SpringUtil;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.NonNull;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.io.File;
import java.lang.reflect.Modifier;
import java.net.InetSocketAddress;
import java.util.List;
import java.util.Objects;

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
            loadPlugin();
            ConfigUtil.load();
            backupService.backup();

            AniUtil.load();
            taskService.start();
            String version = MavenUtils.getVersion();
            log.info("version {}", version);


            for (String ip : NetUtil.localIpv4s()) {
                InetSocketAddress inetSocketAddress = new InetSocketAddress(ip, Integer.parseInt(port));
                if (NetUtil.isOpen(inetSocketAddress, 100)) {
                    log.info("http://{}:{}", ip, port);
                }
            }
        } catch (Exception e) {
            String message = ExceptionUtils.getMessage(e);
            log.error(message, e);
            System.exit(1);
        }
        RuntimeUtil.addShutdownHook(() -> log.info("程序退出..."));
    }

    /**
     * 加载配置目录 plugins 下的外部下载器插件 JAR 并注册为 Spring Bean
     */
    private void loadPlugin() {
        File pluginsDir = PluginService.getPluginsDir();
        if (!FileUtil.isDirectory(pluginsDir)) {
            return;
        }
        List<File> jarFiles = FileUtil.loopFiles(pluginsDir, f -> "jar".equalsIgnoreCase(FileUtil.extName(f)));
        if (CollUtil.isEmpty(jarFiles)) {
            return;
        }

        String currentVersion = MavenUtils.getVersion();
        JarClassLoader classLoader = new JarClassLoader();
        int loadedJars = 0;

        for (File jarFile : jarFiles) {
            PluginInfo info = PluginService.readPluginInfo(jarFile);
            if (Objects.nonNull(info) && StrUtil.isNotBlank(info.getMinVersion())
                    && VersionComparator.INSTANCE.compare(currentVersion, info.getMinVersion()) < 0) {
                log.warn("跳过插件 {} ({}): 需要 ani-rss >= {}, 当前版本 {}",
                        StrUtil.blankToDefault(info.getName(), jarFile.getName()),
                        StrUtil.blankToDefault(info.getVersion(), "unknown"),
                        info.getMinVersion(),
                        currentVersion);
                continue;
            }
            classLoader.addJar(jarFile);
            loadedJars++;
            if (Objects.nonNull(info)) {
                log.info("已装载插件 {} v{} ({})",
                        StrUtil.blankToDefault(info.getName(), jarFile.getName()),
                        StrUtil.blankToDefault(info.getVersion(), "unknown"),
                        jarFile.getName());
            } else {
                log.warn("插件 {} 缺少 plugin.json，已按兼容模式装载", jarFile.getName());
            }
        }

        if (loadedJars == 0) {
            return;
        }

        // 使用独立 JarClassLoader 扫描外部插件（兼容 JDK 25，避免强转 AppClassLoader）
        ClassScanner scanner = new ClassScanner("ani.rss.download",
                clazz -> BaseDownload.class.isAssignableFrom(clazz)
                        && !clazz.isInterface()
                        && !Modifier.isAbstract(clazz.getModifiers())
                        && clazz.getClassLoader() == classLoader);
        scanner.setClassLoader(classLoader);

        for (Class<?> clazz : scanner.scan()) {
            Object bean = ReflectUtil.newInstance(clazz);
            SpringUtil.getConfigurableBeanFactory().autowireBean(bean);
            SpringUtil.registerBean(clazz.getSimpleName(), bean);
            log.info("注册下载器插件 {}", clazz.getSimpleName());
        }
    }
}
