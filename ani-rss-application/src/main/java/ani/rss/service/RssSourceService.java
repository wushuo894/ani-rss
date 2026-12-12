package ani.rss.service;

import ani.rss.entity.dto.RssSourceGroupQueryDTO;
import ani.rss.entity.dto.RssSourceQueryDTO;
import ani.rss.entity.source.RssSourceCatalog;
import ani.rss.entity.source.RssSourceGroup;
import ani.rss.enums.RssSourceTypeEnum;
import cn.hutool.core.lang.Assert;
import cn.hutool.core.util.StrUtil;
import org.springframework.stereotype.Service;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 统一 RSS 数据源调度服务，根据 source 自动分发到 Mikan / AniBT / AnimeGarden
 */
@Service
public class RssSourceService {

    private final Map<RssSourceTypeEnum, RssSourceProvider> providerMap = new EnumMap<>(RssSourceTypeEnum.class);

    public RssSourceService(List<RssSourceProvider> providers) {
        for (RssSourceProvider provider : providers) {
            providerMap.put(provider.type(), provider);
        }
    }

    /**
     * 查询指定数据源的统一番剧目录
     */
    public RssSourceCatalog list(RssSourceQueryDTO query) {
        Assert.notNull(query, "查询参数不能为空");
        RssSourceProvider provider = resolveProvider(query.getSource());
        return provider.listCatalog(query);
    }

    /**
     * 查询指定数据源的统一字幕组列表
     */
    public List<RssSourceGroup> getGroups(RssSourceGroupQueryDTO query) {
        Assert.notNull(query, "查询参数不能为空");
        Assert.isTrue(StrUtil.isNotBlank(query.getId()), "番剧查询凭证 id 不能为空");
        RssSourceProvider provider = resolveProvider(query.getSource());
        return provider.listGroups(query);
    }

    private RssSourceProvider resolveProvider(String source) {
        RssSourceTypeEnum type = RssSourceTypeEnum.from(source);
        RssSourceProvider provider = providerMap.get(type);
        Assert.isTrue(Objects.nonNull(provider), "未注册的数据源提供者: {}", type.getCode());
        return provider;
    }
}
