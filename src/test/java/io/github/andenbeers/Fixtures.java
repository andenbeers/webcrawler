package io.github.andenbeers;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

final class Fixtures {

    static final Path SITE = Path.of("data/site");
    static final Path EXPECTED_REPORT = Path.of("data/sample-report.txt");
    static final String BASE = "http://fixture.test";
    static final String SEED = BASE + "/index.html";

    private Fixtures() { }

    static String url(String path) {
        return BASE + path;
    }

    static List<String> urls(String... paths) {
        List<String> urls = new ArrayList<>();
        for (String path : paths) {
            urls.add(url(path));
        }
        return urls;
    }

    static String html(String path) throws IOException {
        return Files.readString(SITE.resolve(path), StandardCharsets.UTF_8);
    }

    static String expectedReport() throws IOException {
        return Files.readString(EXPECTED_REPORT, StandardCharsets.UTF_8).replace("\r\n", "\n");
    }

    static Crawler crawl(int maxDepth, int maxPages) throws InterruptedException {
        Crawler crawler = new Crawler(new FixtureFetcher(SITE), maxDepth, maxPages, 0);
        crawler.crawl(List.of(SEED));
        return crawler;
    }

    static Crawler fullCrawl() throws InterruptedException {
        return crawl(99, 99);
    }
}
