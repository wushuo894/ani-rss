package ani.rss.controller;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class StrmPlaybackTest {
    @TempDir
    Path season;

    @Test
    void listsSmallHttpStrmAndPreservesTheQueryString() throws Exception {
        String url = "https://example.test/show/S01E02.mkv?sign=example%3D%3A0";
        Files.writeString(season.resolve("Example S01E02.(mkv).strm"), "\uFEFF" + url + "\r\n");
        Files.writeString(season.resolve("Example S01E03.strm"), "file:///tmp/video.mkv");
        Files.writeString(season.resolve("Example S01E04.mkv"), "too small");

        var entries = new PlayController().getPlayItem(season.toFile());

        assertEquals(1, entries.size());
        assertEquals(2.0, entries.getFirst().getEpisode());
        assertEquals("mkv", entries.getFirst().getExtName());
        assertEquals(url, entries.getFirst().getStreamUrl());
        assertNull(entries.getFirst().getFilename());
    }
}
