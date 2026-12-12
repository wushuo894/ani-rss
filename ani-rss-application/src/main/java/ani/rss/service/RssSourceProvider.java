package ani.rss.service;

import ani.rss.entity.dto.RssSourceGroupQueryDTO;
import ani.rss.entity.dto.RssSourceQueryDTO;
import ani.rss.entity.source.RssSourceCatalog;
import ani.rss.entity.source.RssSourceGroup;
import ani.rss.enums.RssSourceTypeEnum;

import java.util.List;

/**
 * 番剧 RSS 数据源提供者统一接口
 */
public interface RssSourceProvider {

    /**
     * 返回当前实现对应的数据源类型
     */
    RssSourceTypeEnum type();

    /**
     * 查询统一番剧目录
     */
    RssSourceCatalog listCatalog(RssSourceQueryDTO query);

    /**
     * 查询指定番剧下的统一字幕组列表
     */
    List<RssSourceGroup> listGroups(RssSourceGroupQueryDTO query);
}
