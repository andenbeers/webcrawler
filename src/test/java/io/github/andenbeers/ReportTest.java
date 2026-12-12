package io.github.andenbeers;

import static io.github.andenbeers.Fixtures.SEED;
import static io.github.andenbeers.Fixtures.url;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.util.List;
import org.junit.jupiter.api.Test;

class ReportTest {

    @Test
    void fullFixtureReportMatchesTheSavedOne() throws Exception {
        assertEquals(Fixtures.expectedReport(), Report.build(Fixtures.fullCrawl()));
    }

    @Test
    void delayDoesNotChangeTheReport() throws Exception {
        Crawler crawler = new Crawler(new FixtureFetcher(Fixtures.SITE), 99, 99, 5);
        crawler.crawl(List.of(SEED));
        assertEquals(Fixtures.expectedReport(), Report.build(crawler));
    }

    @Test
    void hasEverySectionInOrder() throws InterruptedException {
        String report = Report.build(Fixtures.fullCrawl());
        int summary = report.indexOf("SUMMARY");
        int pages = report.indexOf("PAGES (in fetch order)");
        int failed = report.indexOf("\nFAILED\n");
        int skipped = report.indexOf("\nSKIPPED\n");
        int duplicates = report.indexOf("\nDUPLICATES\n");
        assertTrue(summary < pages && pages < failed && failed < skipped && skipped < duplicates);
        assertTrue(report.contains(url("/missing.html") + "  status 404\n"));
        assertTrue(report.contains("https://www.example.org/  reason: other domain\n"));
        assertFalse(report.contains("\r"));
    }

    @Test
    void emptyCrawlerGivesZeros() {
        String report = Report.build(new Crawler(new FakeFetcher(), 1, 1, 0));
        assertTrue(report.contains("discovered: 0\n"));
        assertTrue(report.contains("duplicate links: 0 (0 distinct URLs)"));
    }

    @Test
    void pageWithoutTitleOrLinks() throws InterruptedException {
        Crawler crawler = new Crawler(new FakeFetcher().page(SEED, "text"), 1, 1, 0);
        crawler.crawl(List.of(SEED));
        String report = Report.build(crawler);
        assertTrue(report.contains("   title: \n"));
        assertTrue(report.contains("   links (0):\n"));
    }

    @Test
    void showsNetworkErrors() throws InterruptedException {
        Crawler crawler = new Crawler(new FakeFetcher().error(SEED), 1, 1, 0);
        crawler.crawl(List.of(SEED));
        assertTrue(Report.build(crawler).contains(SEED + "  error: IOException: boom\n"));
    }

    @Test
    void nullCrawlerIsRejected() throws IOException {
        assertThrows(NullPointerException.class, () -> Report.build(null));
    }
}
