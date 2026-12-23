package ani.rss.handle;

import ani.rss.commons.GsonStatic;
import cn.hutool.core.io.FileUtil;
import cn.hutool.core.util.StrUtil;
import lombok.extern.slf4j.Slf4j;

import java.io.File;
import java.util.List;
import java.util.Objects;

/**
 * JSON 文件读取器（缺失时通过 JsonWriter 原子落盘默认值，空文件安全回退）
 */
@Slf4j
public class JsonReader {

    private final File jsonFile;

    private JsonReader(File jsonFile) {
        this.jsonFile = jsonFile;
    }

    public static JsonReader getInstance(File jsonFile) {
        return new JsonReader(jsonFile);
    }

    public <T> T toObject(Class<T> tClass) {
        T object = toObject(tClass, null);
        Objects.requireNonNull(object);
        return object;
    }

    public <T> T toObject(Class<T> tClass, T defaultValue) {
        if (jsonFile.exists()) {
            String json = FileUtil.readUtf8String(jsonFile);
            if (StrUtil.isBlank(json)) {
                log.warn("JSON 文件内容为空，回退默认值: {}", jsonFile);
                return defaultValue;
            }
            T parsed = GsonStatic.fromJson(json, tClass);
            return Objects.nonNull(parsed) ? parsed : defaultValue;
        }
        if (Objects.nonNull(defaultValue)) {
            JsonWriter.getInstance(jsonFile).writer(defaultValue);
            return defaultValue;
        }
        return null;
    }

    public <T> List<T> toList(Class<T> tClass) {
        List<T> list = toList(tClass, null);
        Objects.requireNonNull(list);
        return list;
    }

    public <T> List<T> toList(Class<T> tClass, List<T> defaultValue) {
        if (jsonFile.exists()) {
            String json = FileUtil.readUtf8String(jsonFile);
            if (StrUtil.isBlank(json)) {
                log.warn("JSON 列表文件内容为空，回退默认值: {}", jsonFile);
                return defaultValue;
            }
            List<T> parsed = GsonStatic.fromJsonList(json, tClass);
            return Objects.nonNull(parsed) ? parsed : defaultValue;
        }
        if (Objects.nonNull(defaultValue)) {
            JsonWriter.getInstance(jsonFile).writer(defaultValue);
            return defaultValue;
        }
        return null;
    }
}
