package ani.rss.service;

import ani.rss.download.BaseDownload;
import ani.rss.entity.Ani;
import ani.rss.entity.CollectionInfo;
import ani.rss.entity.Item;
import ani.rss.util.other.ConfigUtil;
import ani.rss.util.other.TorrentUtil;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class CollectionPluginTest {
    @Test
    void pluginSubmissionUsesThePreviewAndRealTorrentMetadata() throws Exception {
        String previous = ConfigUtil.CONFIG.getDownloadToolType();
        var plugin = mock(BaseDownload.class);
        var service = spy(new CollectionService());
        when(plugin.supportsCollections()).thenReturn(true);
        var preview = List.of(new Item().setTitle("01.mkv").setReName("Show E01.mkv").setLength(100L));
        String torrent = Base64.getEncoder().encodeToString(
                "d4:infod6:lengthi100e4:name6:01.mkv6:pieces20:00000000000000000000ee".getBytes(StandardCharsets.US_ASCII));
        var collection = new CollectionInfo().setTorrent(torrent).setAni(new Ani()
                .setTitle("Show").setSubgroup("Group").setSeason(1).setCustomDownloadPathTemplate("/anime/Show"));
        doReturn(preview).when(service).preview(collection);
        try (var downloader = mockStatic(TorrentUtil.class)) {
            ConfigUtil.CONFIG.setDownloadToolType("Example");
            downloader.when(TorrentUtil::login).thenReturn(true);
            downloader.when(() -> TorrentUtil.getDownload("Example")).thenReturn(plugin);
            doAnswer(call -> {
                var file = call.getArgument(1, java.io.File.class);
                var metadata = ani.rss.util.other.TorrentMetadata.from(file);
                org.junit.jupiter.api.Assertions.assertEquals(40, metadata.getHash().length());
                org.junit.jupiter.api.Assertions.assertTrue(metadata.getMagnetUri().contains("urn:btih:"));
                return null;
            }).when(plugin).downloadCollection(anyString(), any(java.io.File.class), anyString(), anyList(), anyList(), any());
            service.startCollection(collection);
            verify(plugin).downloadCollection(eq("[Group] Show 第1季"),
                    any(java.io.File.class),
                    eq("/anime/Show"), eq(preview), eq(List.of("ANI-RSS合集下载", "Group")), eq(collection.getAni()));
        } finally {
            ConfigUtil.CONFIG.setDownloadToolType(previous);
        }
    }
}
