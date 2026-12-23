package ani.rss.util.other;

import ani.rss.entity.passkey.PasskeyCredential;
import ani.rss.handle.JsonReader;
import ani.rss.handle.JsonWriter;
import cn.hutool.core.util.ObjectUtil;
import cn.hutool.core.util.StrUtil;
import lombok.extern.slf4j.Slf4j;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Passkey 通行密钥持久化工具（读写 configDir/passkeys.json）
 */
@Slf4j
public class PasskeyUtil {

    public static final String FILE_NAME = "passkeys.json";

    public static final List<PasskeyCredential> PASSKEY_LIST = new CopyOnWriteArrayList<>();

    /**
     * 获取 passkeys.json 文件路径
     */
    public static File getPasskeyFile() {
        File configDir = ConfigUtil.getConfigDir();
        return new File(configDir + File.separator + FILE_NAME);
    }

    /**
     * 从磁盘加载 Passkey 列表；文件不存在时保持空列表且不主动创建空文件
     */
    public static synchronized void load() {
        File file = getPasskeyFile();
        PASSKEY_LIST.clear();
        if (!file.exists()) {
            log.debug("未找到 Passkey 文件，跳过加载: {}", file);
            return;
        }
        try {
            List<PasskeyCredential> list = JsonReader.getInstance(file)
                    .toList(PasskeyCredential.class, new ArrayList<>());
            if (Objects.nonNull(list)) {
                for (PasskeyCredential item : list) {
                    if (Objects.nonNull(item) && StrUtil.isNotBlank(item.getCredentialId())) {
                        PASSKEY_LIST.add(item);
                    }
                }
            }
            log.debug("加载 Passkey 凭证 {} 条: {}", PASSKEY_LIST.size(), file);
        } catch (Exception e) {
            log.error("加载 Passkey 文件失败: {}", file, e);
        }
    }

    /**
     * 将内存中的 Passkey 列表原子写入 passkeys.json
     */
    public static synchronized void sync() {
        File file = getPasskeyFile();
        try {
            JsonWriter.getInstance(file).writer(new ArrayList<>(PASSKEY_LIST));
            log.debug("保存 Passkey 文件成功: {}", file);
        } catch (Exception e) {
            log.error("保存 Passkey 文件失败: {}", file, e);
            throw new IllegalStateException("保存 Passkey 文件失败: " + e.getMessage(), e);
        }
    }

    /**
     * 返回当前全部 Passkey 的浅拷贝快照
     */
    public static List<PasskeyCredential> list() {
        return new ArrayList<>(PASSKEY_LIST);
    }

    /**
     * 按 RP ID 过滤已绑定的 Passkey
     */
    public static List<PasskeyCredential> listByRpId(String rpId) {
        if (StrUtil.isBlank(rpId)) {
            return List.of();
        }
        return PASSKEY_LIST.stream()
                .filter(item -> rpId.equalsIgnoreCase(item.getRpId()))
                .toList();
    }

    /**
     * 按 Credential ID 与 RP ID 查找凭证
     */
    public static Optional<PasskeyCredential> findByCredentialIdAndRpId(String credentialId, String rpId) {
        if (StrUtil.isBlank(credentialId) || StrUtil.isBlank(rpId)) {
            return Optional.empty();
        }
        return PASSKEY_LIST.stream()
                .filter(item -> credentialId.equals(item.getCredentialId()) && rpId.equalsIgnoreCase(item.getRpId()))
                .findFirst();
    }

    /**
     * 新增凭证并落盘
     */
    public static synchronized void add(PasskeyCredential credential) {
        PASSKEY_LIST.add(ObjectUtil.clone(credential));
        sync();
    }

    /**
     * 重命名指定凭证并落盘
     */
    public static synchronized boolean rename(String id, String newName) {
        for (PasskeyCredential item : PASSKEY_LIST) {
            if (StrUtil.equals(item.getId(), id)) {
                item.setName(newName);
                sync();
                return true;
            }
        }
        return false;
    }

    /**
     * 删除指定凭证并落盘
     */
    public static synchronized boolean delete(String id) {
        boolean removed = PASSKEY_LIST.removeIf(item -> StrUtil.equals(item.getId(), id));
        if (removed) {
            sync();
        }
        return removed;
    }

    /**
     * 登录验签通过后更新计数器与最近使用时间并落盘
     */
    public static synchronized void updateAfterLogin(String credentialId, long newSignCount, Boolean backupState) {
        long now = System.currentTimeMillis();
        for (PasskeyCredential item : PASSKEY_LIST) {
            if (StrUtil.equals(item.getCredentialId(), credentialId)) {
                item.setSignCount(newSignCount);
                if (Objects.nonNull(backupState)) {
                    item.setBackupState(backupState);
                }
                item.setLastUsedAt(now);
                sync();
                return;
            }
        }
    }
}
