package ani.rss.commons;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.bean.copier.CopyOptions;
import cn.hutool.core.lang.func.Func1;
import cn.hutool.core.lang.func.LambdaUtil;

import java.util.Arrays;

/**
 * Bean 属性拷贝工具，封装常用的忽略 null 覆盖与默认值补全模式。
 */
public class BeanUtils {

    private static final CopyOptions IGNORE_NULL = CopyOptions.create().ignoreNullValue();

    private static final CopyOptions FILL_DEFAULTS = CopyOptions.create()
            .ignoreNullValue()
            .setOverride(false);

    /**
     * 忽略源对象中的 null 值拷贝到目标对象。
     */
    public static void copyIgnoreNull(Object source, Object target) {
        BeanUtil.copyProperties(source, target, IGNORE_NULL);
    }

    /**
     * 忽略源对象中的 null 值及指定属性拷贝到目标对象。
     */
    public static void copyIgnoreNull(Object source, Object target, String... ignoreProperties) {
        BeanUtil.copyProperties(source, target, CopyOptions.create().ignoreNullValue().setIgnoreProperties(ignoreProperties));
    }

    /**
     * 忽略源对象中的 null 值及指定属性（方法引用）拷贝到目标对象。
     */
    @SafeVarargs
    public static <P> void copyIgnoreNull(P source, P target, Func1<P, ?>... ignoreProperties) {
        String[] fields = Arrays.stream(ignoreProperties)
                .map(LambdaUtil::getFieldName)
                .toArray(String[]::new);
        copyIgnoreNull(source, target, fields);
    }

    /**
     * 仅用源对象的非 null 值补全目标对象中为 null 的字段，不覆盖已有值。
     */
    public static void fillDefaults(Object source, Object target) {
        BeanUtil.copyProperties(source, target, FILL_DEFAULTS);
    }
}
