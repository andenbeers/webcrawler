package io.github.andenbeers;

import static io.github.andenbeers.Fixtures.url;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeFalse;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class MainTest {

    private final ByteArrayOutputStream out = new ByteArrayOutputStream();
    private final ByteArrayOutputStream err = new ByteArrayOutputStream();

    private int run(String... args) {
        return Main.run(args, print(out), print(err));
    }

    private static PrintStream print(ByteArrayOutputStream stream) {
        return new PrintStream(stream, true, StandardCharsets.UTF_8);
    }

    private String out() {
        return out.toString(StandardCharsets.UTF_8);
    }

    private String err() {
        return err.toString(StandardCharsets.UTF_8);
    }

    @Test
    void offlineDefaultsStopAtDepthThree() {
        assertEquals(0, run("--offline"));
        assertTrue(out().contains("fetched: 12\n"));
        assertTrue(out().contains(url("/deep/level4.html") + "  reason: depth limit"));
        assertEquals("", err());
    }

    @Test
    void fullOfflineCrawlMatchesTheSavedReport() throws IOException {
        assertEquals(0, run("--offline", "--depth", "99", "--pages", "99"));
        assertEquals(Fixtures.expectedReport(), out());
    }

    @Test
    void pageAndDepthOptions() {
        assertEquals(0, run("--offline", "--pages", "5"));
        assertTrue(out().contains("fetched: 4\n"));
        assertTrue(out().contains("failed: 1\n"));
        out.reset();
        assertEquals(0, run(url("/about.html"), "--depth", "0", "--offline"));
        assertTrue(out().contains("fetched: 1\n"));
    }

    @Test
    void severalSeedsAreCrawledOnce() {
        assertEquals(0, run("--offline", url("/about.html"), url("/contact.html"), url("/about.html"),
                "--depth", "0"));
        assertTrue(out().contains("fetched: 2\n"));
    }

    @Test
    void outWritesTheFileOnly(@TempDir Path dir) throws IOException {
        Path file = dir.resolve("report.txt");
        assertEquals(0, run("--offline", "--depth", "99", "--pages", "99", "--out", file.toString()));
        assertEquals("", out());
        assertEquals(Fixtures.expectedReport(), Files.readString(file));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "--offline --depth",
            "--offline --depth abc",
            "--offline --depth -1",
            "--offline --depth 99999999999",
            "--offline --pages 0",
            "--offline --delay -5",
            "--offline --delay --pages 2",
            "--offline --out",
            "--offline --verbose",
            "--offline -x",
            "--offline mailto:a@b.c",
            "--offline nonsense",
            "--depth 2"
    })
    void badArgumentsPrintUsage(String line) {
        assertEquals(2, run(line.split(" ")));
        assertTrue(err().startsWith("Error: "));
        assertTrue(err().contains(Main.USAGE));
        assertEquals("", out());
    }

    @Test
    void outToMissingFolderOrDirectoryFailsBeforeCrawling(@TempDir Path dir) {
        assertEquals(2, run("--offline", "--out", dir.resolve("no/such.txt").toString()));
        assertEquals(2, run("--offline", "--out", dir.toString()));
        assertEquals("", out());
    }

    @Test
    void failedWriteStillPrintsTheReport(@TempDir Path dir) throws IOException {
        Path file = Files.createFile(dir.resolve("locked.txt"));
        assumeFalse(!file.toFile().setWritable(false) || Files.isWritable(file));
        try {
            assertEquals(1, run("--offline", "--out", file.toString()));
            assertTrue(out().startsWith("CRAWL REPORT"));
            assertTrue(err().contains("could not write"));
        } finally {
            file.toFile().setWritable(true);
        }
    }

    @Test
    void missingFixtureFolderIsReported(@TempDir Path dir) {
        assertEquals(2, Main.run(new String[] {"--offline"}, print(out), print(err), dir.resolve("nope")));
        assertTrue(err().contains("project root"));
    }

    @Test
    void liveModeCrawlsALoopbackServer() throws IOException {
        try (LoopbackServer server = new LoopbackServer()) {
            server.serveFolder(Fixtures.SITE);
            assertEquals(0, run("--delay", "0", "--depth", "99", server.url("/index.html")));
            assertEquals("/robots.txt", server.paths.get(0));
            assertTrue(server.userAgents.stream().allMatch("WebCrawlerClassProject/1.0"::equals));
            assertTrue(out().contains("fetched: 14\n"));
            assertTrue(out().contains(server.url("/missing.html") + "  status 404"));
            assertTrue(out().contains(server.url("/private/secret.html") + "  reason: robots.txt"));
        }
    }

    @Test
    void unreachableServerStillGivesAReport() throws IOException {
        LoopbackServer server = new LoopbackServer();
        String seed = server.url("/index.html");
        server.close();
        assertEquals(0, run("--delay", "0", seed));
        assertTrue(out().contains(seed + "  reason: robots.txt unavailable"));
    }
}
