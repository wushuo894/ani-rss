package ani.rss.service;

import ani.rss.commons.MavenUtils;
import ani.rss.entity.UpdateInfo;
import ani.rss.update.BaseUpdate;
import cn.hutool.core.lang.Assert;
import cn.hutool.core.thread.ThreadUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.io.File;
import java.util.concurrent.atomic.AtomicBoolean;

@Slf4j
@Service
@RequiredArgsConstructor
public class UpdateService {

    private final GithubService githubService;
    private final AtomicBoolean updating = new AtomicBoolean();

    public enum StartResult {
        STARTED,
        IN_PROGRESS,
        NO_UPDATE
    }

    /**
     * 查询当前程序可用的 GitHub 发布版本。
     */
    public synchronized UpdateInfo checkUpdate() {
        return githubService.getUpdateInfo("wushuo894", "ani-rss", "ani-rss.jar", MavenUtils.getVersion());
    }

    /**
     * 从查询版本开始持有更新锁，直到异步替换结束，避免重复执行。
     */
    public StartResult startUpdate() {
        if (!updating.compareAndSet(false, true)) {
            return StartResult.IN_PROGRESS;
        }

        boolean submitted = false;
        try {
            UpdateInfo updateInfo = checkUpdate();
            if (!Boolean.TRUE.equals(updateInfo.getUpdate())) {
                return StartResult.NO_UPDATE;
            }
            String version = updateInfo.getLatest();
            log.info("开始更新至 v{}", version);
            Runnable applyUpdate = prepareUpdate(updateInfo);
            ThreadUtil.execute(() -> finishUpdate(version, applyUpdate));
            submitted = true;
            return StartResult.STARTED;
        } finally {
            if (!submitted) {
                updating.set(false);
            }
        }
    }

    /**
     * 下载并校验更新文件，返回由调用方安排执行的平台更新操作。
     *
     * @param updateInfo 待安装版本的信息
     * @return 替换或暂存 JAR 并退出进程的操作
     */
    Runnable prepareUpdate(UpdateInfo updateInfo) {
        MavenUtils.CurrentFile currentFile = MavenUtils.getCurrentFile();

        Assert.isTrue(currentFile.isFile(), "不支持更新");

        BaseUpdate baseUpdate = BaseUpdate.getInstance();

        File updateFile = baseUpdate.downloadUpdateFile(updateInfo);

        return () -> baseUpdate.update(updateFile);
    }

    /**
     * 交由平台实现替换或暂存 JAR，异常退出本次操作后允许重试。
     */
    private void finishUpdate(String version, Runnable applyUpdate) {
        try {
            applyUpdate.run();
        } catch (Exception e) {
            log.error("应用更新 v{} 失败", version, e);
        } finally {
            updating.set(false);
        }
    }
}
