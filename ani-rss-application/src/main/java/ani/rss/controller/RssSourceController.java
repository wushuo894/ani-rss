package ani.rss.controller;

import ani.rss.annotation.Auth;
import ani.rss.entity.dto.RssSourceGroupQueryDTO;
import ani.rss.entity.dto.RssSourceQueryDTO;
import ani.rss.entity.source.RssSourceCatalog;
import ani.rss.entity.source.RssSourceGroup;
import ani.rss.entity.web.Result;
import ani.rss.service.RssSourceService;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.annotation.Resource;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 统一 RSS 数据源（Mikan / AniBT / AnimeGarden）接口
 */
@RestController
@RequestMapping("/rssSource")
public class RssSourceController extends BaseController {

    @Resource
    private RssSourceService rssSourceService;

    @Auth
    @Operation(summary = "获取指定 RSS 数据源的番剧列表")
    @PostMapping("/list")
    public Result<RssSourceCatalog> list(@RequestBody RssSourceQueryDTO query) {
        return Result.success(rssSourceService.list(query));
    }

    @Auth
    @Operation(summary = "获取指定 RSS 数据源的番剧字幕组列表")
    @PostMapping("/groups")
    public Result<List<RssSourceGroup>> groups(@RequestBody RssSourceGroupQueryDTO query) {
        return Result.success(rssSourceService.getGroups(query));
    }
}
