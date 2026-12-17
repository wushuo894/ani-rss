package ani.rss.update;

import ani.rss.commons.FileUtils;
import ani.rss.commons.MavenUtils;
import ani.rss.entity.Global;
import ani.rss.entity.UpdateInfo;
import ani.rss.util.basic.HttpReq;
import cn.hutool.core.io.FileUtil;
import cn.hutool.core.io.IORuntimeException;
import cn.hutool.core.io.IoUtil;
import cn.hutool.core.io.StreamProgress;
import cn.hutool.core.lang.Assert;
import cn.hutool.crypto.SecureUtil;
import org.slf4j.LoggerFactory;

import java.io.File;
import java.io.IOException;

@FunctionalInterface
public interface BaseUpdate {
    /**
     * 根据启动方式选择更新实现，桌面端托管的 JAR 交给桌面端替换。
     */
    static BaseUpdate getInstance() {
        if (Global.ARGS.contains("--ani-rss-desktop=true")) {
            return new DesktopUpdate();
        }

        return new LinuxUpdate();
    }

    void update(File updateFile);

    /**
     * 流式下载发布附件并记录进度，再校验文件大小及 SHA-256。
     */
    default File downloadUpdateFile(UpdateInfo updateInfo) {
        var log = LoggerFactory.getLogger(BaseUpdate.class);
        MavenUtils.CurrentFile currentFile = MavenUtils.getCurrentFile();
        File file = new File(currentFile.getFile() + ".tmp");

        String downloadUrl = updateInfo.getDownloadUrl();
        String sha256 = updateInfo.getSha256();
        long size = updateInfo.getSize();
        String version = updateInfo.getLatest();
        String totalSize = size >= 0 ? FileUtils.formatSize(size, true) : "未知";

        HttpReq.get(downloadUrl)
                .then(res -> {
                    HttpReq.assertStatus(res);
                    try (var in = res.bodyStream(); var out = FileUtil.getOutputStream(file)) {
                        IoUtil.copy(in, out, IoUtil.DEFAULT_BUFFER_SIZE, new StreamProgress() {
                            private int lastLoggedPercent = -1;

                            @Override
                            public void start() {
                                log.info("开始下载更新 v{}，文件大小 {}", version, totalSize);
                            }

                            /** 整数百分比变化时才记录进度。 */
                            @Override
                            public void progress(long total, long downloaded) {
                                if (size <= 0 || downloaded >= size) {
                                    return;
                                }
                                int percent = (int) (downloaded * 100.0 / size);
                                if (percent == lastLoggedPercent) {
                                    return;
                                }
                                lastLoggedPercent = percent;
                                log.info("更新 v{} 下载进度 {}%（{} / {}）", version, percent,
                                        FileUtils.formatSize(downloaded, true), totalSize);
                            }

                            @Override
                            public void finish() {
                                log.info("更新 v{} 下载结束，开始校验文件", version);
                            }
                        });
                    } catch (IOException e) {
                        throw new IORuntimeException(e);
                    }
                    Assert.isTrue(file.length() == size, "下载出现问题");
                    Assert.isTrue(SecureUtil.sha256(file).equals(sha256), "更新文件的 sha256 不匹配");
                    log.info("更新 v{} 下载进度 100%（{}），文件校验通过", version, totalSize);
                });

        return file;
    }
}
