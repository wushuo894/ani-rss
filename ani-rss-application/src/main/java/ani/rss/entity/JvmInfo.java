package ani.rss.entity;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serializable;
import java.util.List;

/**
 * JDK 与 JVM 运行信息
 */
@Data
@Accessors(chain = true)
@Schema(description = "JDK 与 JVM 运行信息")
public class JvmInfo implements Serializable {
    @Schema(description = "JDK 版本")
    private String javaVersion;

    @Schema(description = "JDK 供应商")
    private String javaVendor;

    @Schema(description = "JVM 名称")
    private String vmName;

    @Schema(description = "JVM 版本")
    private String vmVersion;

    @Schema(description = "操作系统名称")
    private String osName;

    @Schema(description = "操作系统版本")
    private String osVersion;

    @Schema(description = "系统架构")
    private String osArch;

    @Schema(description = "可用 CPU 核心数")
    private Integer availableProcessors;

    @Schema(description = "默认时区")
    private String timezone;

    @Schema(description = "默认字符集")
    private String fileEncoding;

    @Schema(description = "运行时长(毫秒)")
    private Long uptime;

    @Schema(description = "启动时间戳(毫秒)")
    private Long startTime;

    @Schema(description = "堆内存已用(字节)")
    private Long heapUsed;

    @Schema(description = "堆内存已提交(字节)")
    private Long heapCommitted;

    @Schema(description = "堆内存最大(字节)")
    private Long heapMax;

    @Schema(description = "非堆内存已用(字节)")
    private Long nonHeapUsed;

    @Schema(description = "非堆内存已提交(字节)")
    private Long nonHeapCommitted;

    @Schema(description = "非堆内存最大(字节)")
    private Long nonHeapMax;

    @Schema(description = "当前活动线程数")
    private Integer threadCount;

    @Schema(description = "峰值线程数")
    private Integer peakThreadCount;

    @Schema(description = "守护线程数")
    private Integer daemonThreadCount;

    @Schema(description = "GC 收集器信息")
    private List<GcInfo> gcList;

    @Schema(description = "JVM 启动参数(已脱敏)")
    private List<String> inputArguments;

    @Data
    @Accessors(chain = true)
    @Schema(description = "GC 收集器信息")
    public static class GcInfo implements Serializable {
        @Schema(description = "收集器名称")
        private String name;

        @Schema(description = "累计回收次数")
        private Long collectionCount;

        @Schema(description = "累计回收耗时(毫秒)")
        private Long collectionTime;
    }
}
