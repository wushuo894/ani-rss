package ani.rss.controller;

import ani.rss.annotation.Auth;
import ani.rss.auth.fun.IpWhitelist;
import ani.rss.commons.ExceptionUtils;
import ani.rss.commons.MavenUtils;
import ani.rss.entity.About;
import ani.rss.entity.Global;
import ani.rss.entity.JvmInfo;
import ani.rss.entity.web.Result;
import ani.rss.service.UpdateService;
import cn.hutool.core.thread.ThreadUtil;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.lang.management.ManagementFactory;
import java.lang.management.MemoryMXBean;
import java.lang.management.MemoryUsage;
import java.lang.management.RuntimeMXBean;
import java.lang.management.ThreadMXBean;
import java.nio.charset.Charset;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

@Slf4j
@RestController
public class AboutController extends BaseController {

    @Resource
    private UpdateService updateService;

    @Auth
    @Operation(summary = "查看关于信息")
    @PostMapping("/about")
    public Result<About> about() {
        return Result.success(updateService.about());
    }

    @Auth
    @Operation(summary = "查看 JDK 与 JVM 运行信息")
    @PostMapping("/jvm")
    public Result<JvmInfo> jvm() {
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
                .map(AboutController::sanitizeJvmArg)
                .toList();

        JvmInfo info = new JvmInfo()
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

        return Result.success(info);
    }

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

    @Auth
    @Operation(summary = "停止服务")
    @PostMapping("/stop")
    public Result<Void> stop(@RequestParam("status") Integer status) {
        String s = List.of("重启", "关闭").get(status);

        MavenUtils.CurrentFile currentFile = MavenUtils.getCurrentFile();
        if (currentFile.isExe() && s.equals("重启")) {
            log.error("Windows 端不支持重启");
            return Result.error("Windows 端不支持重启");
        }

        log.info("正在{}", s);
        ThreadUtil.execute(() -> {
            ThreadUtil.sleep(3000);
            System.exit(status);
        });
        return Result.success("正在{}", s);
    }

    @Auth
    @Operation(summary = "更新")
    @PostMapping("/update")
    public Result<Void> update() {
        About about = updateService.about();
        try {
            updateService.update(about);
            return Result.success("更新成功, 正在重启...");
        } catch (Exception e) {
            String message = ExceptionUtils.getMessage(e);
            log.info("更新失败 {}, {}", about.getLatest(), message);
            return Result.success("更新失败 {}, {}", about.getLatest(), message);
        }
    }

    private final IpWhitelist ipWhitelist = new IpWhitelist();

    @Operation(summary = "IP白名单测试")
    @PostMapping("/testIpWhitelist")
    public Result<Void> testIpWhitelist() {
        HttpServletRequest request = Global.REQUEST.get();
        Boolean b = ipWhitelist.apply(request);
        if (b) {
            return Result.success();
        }
        return Result.error();
    }
}
