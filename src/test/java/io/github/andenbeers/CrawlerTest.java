package io.github.andenbeers;

import static io.github.andenbeers.FakeFetcher.links;
import static io.github.andenbeers.Fixtures.SEED;
import static io.github.andenbeers.Fixtures.url;
import static io.github.andenbeers.Fixtures.urls;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class CrawlerTest {

    private static final List<String> ORDER = urls("/index.html", "/about.html", "/products/list.html",
            "/blog/post1.html", "/redirect.html", "/deep/level1.html", "/contact.html", "/products/item1.html",
            "/products/item2.html", "/blog/post2.html", "/deep/level2.html", "/deep/level3.html",
            "/deep/level4.html", "/deep/level5.html");

    private static Crawler crawl(FakeFetcher fetcher, int maxDepth, int maxPages, String... seeds)
            throws InterruptedException {
        Crawler crawler = new Crawler(fetcher, maxDepth, maxPages, 0);
        crawler.crawl(Arrays.asList(seeds));
        return crawler;
    }

    private static Crawler crawl(FakeFetcher fetcher) throws InterruptedException {
        return crawl(fetcher, 99, 99, SEED);
    }

    private static FakeFetcher recordingFixture() {
        FakeFetcher fake = new FakeFetcher();
        FixtureFetcher fixture = new FixtureFetcher(Fixtures.SITE);
        List<String> pages = new java.util.ArrayList<>(ORDER);
        pages.add(url("/missing.html"));
        pages.add(url("/robots.txt"));
        pages.add(url("/private/secret.html"));
        for (String page : pages) {
            fake.on(page, fixture::fetch);
        }
        return fake;
    }

    @Test
    void fetchesTheFixtureInBreadthFirstOrder() throws InterruptedException {
        assertEquals(ORDER, Fixtures.fullCrawl().fetched());
    }

    @Test
    void countsMatchTheFixture() throws InterruptedException {
        Crawler crawler = Fixtures.fullCrawl();
        assertEquals(17, crawler.discovered().size());
        assertEquals(15, crawler.queued().size());
        assertEquals(14, crawler.fetched().size());
        assertEquals(1, crawler.failed().size());
        assertEquals(2, crawler.skipped().size());
        assertEquals(18, crawler.duplicates().values().stream().mapToInt(Integer::intValue).sum());
        assertEquals(7, crawler.duplicates().size());
    }

    @Test
    void categoriesAddUp() throws InterruptedException {
        Crawler crawler = Fixtures.fullCrawl();
        assertEquals(crawler.discovered().size(), crawler.queued().size() + crawler.skipped().size());
        assertEquals(crawler.queued().size(), crawler.fetched().size() + crawler.failed().size());
        Set<String> overlap = new HashSet<>(crawler.queued());
        overlap.retainAll(crawler.skipped().keySet());
        assertTrue(overlap.isEmpty());
    }

    @Test
    void recordsWhyThingsWereSkippedOrFailed() throws InterruptedException {
        Crawler crawler = Fixtures.fullCrawl();
        assertEquals("other domain", crawler.skipped().get("https://www.example.org/"));
        assertEquals("robots.txt", crawler.skipped().get(url("/private/secret.html")));
        assertEquals(Map.of(url("/missing.html"), "status 404"), crawler.failed());
    }

    @Test
    void neverRequestsBlockedOrOutsidePages() throws InterruptedException {
        FakeFetcher fetcher = recordingFixture();
        crawl(fetcher);
        assertEquals(url("/robots.txt"), fetcher.requests.get(0));
        assertEquals(1, fetcher.count(url("/robots.txt")));
        assertEquals(16, fetcher.requests.size());
        assertEquals(16, new HashSet<>(fetcher.requests).size());
        assertEquals(0, fetcher.count(url("/private/secret.html")));
        assertEquals(0, fetcher.count("https://www.example.org/"));
    }

    @Test
    void recordsDepthPagesAndGraph() throws InterruptedException {
        Crawler crawler = Fixtures.fullCrawl();
        assertEquals(0, crawler.depths().get(SEED));
        assertEquals(1, crawler.depths().get(url("/about.html")));
        assertEquals(2, crawler.depths().get(url("/contact.html")));
        assertEquals(5, crawler.depths().get(url("/deep/level5.html")));
        assertEquals(ORDER, List.copyOf(crawler.pages().keySet()));
        assertEquals(ORDER, List.copyOf(crawler.graph().keySet()));
        assertEquals(8, crawler.graph().get(SEED).size());
        assertTrue(crawler.pages().values().stream().allMatch(page -> page.status() == 200));
        assertEquals("", crawler.pages().get(url("/blog/post2.html")).title());
    }

    @Test
    void depthZeroOnlyFetchesTheSeed() throws InterruptedException {
        Crawler crawler = Fixtures.crawl(0, 99);
        assertEquals(List.of(SEED), crawler.fetched());
        assertEquals("depth limit", crawler.skipped().get(url("/about.html")));
        assertEquals("other domain", crawler.skipped().get("https://www.example.org/"));
    }

    @Test
    void depthLimitStopsTheChain() throws InterruptedException {
        Crawler crawler = Fixtures.crawl(2, 99);
        assertEquals(ORDER.subList(0, 11), crawler.fetched());
        assertFalse(crawler.queued().contains(url("/deep/level3.html")));
    }

    @Test
    void pageLimitCountsFailedPages() throws InterruptedException {
        Crawler crawler = Fixtures.crawl(99, 5);
        assertEquals(ORDER.subList(0, 4), crawler.fetched());
        assertEquals(5, crawler.queued().size());
        assertTrue(crawler.failed().containsKey(url("/missing.html")));
        assertEquals(6, crawler.skipped().values().stream().filter("page limit"::equals).count());
    }

    @Test
    void skipReasonPrecedence() throws InterruptedException {
        FakeFetcher fetcher = new FakeFetcher()
                .page(url("/robots.txt"), "User-agent: *\nDisallow: /no/")
                .page(SEED, links("https://other.test/", "/no/x", "/deep"));
        Crawler crawler = crawl(fetcher, 0, 1, SEED);
        assertEquals("other domain", crawler.skipped().get("https://other.test/"));
        assertEquals("robots.txt", crawler.skipped().get(url("/no/x")));
        assertEquals("depth limit", crawler.skipped().get(url("/deep")));
    }

    @Test
    void isDeterministic() throws InterruptedException {
        assertEquals(Report.build(Fixtures.fullCrawl()), Report.build(Fixtures.fullCrawl()));
    }

    @Test
    void terminatesOnCyclesWithAHugeLimit() throws InterruptedException {
        assertEquals(14, Fixtures.crawl(Integer.MAX_VALUE, Integer.MAX_VALUE).fetched().size());
    }

    @Test
    void crawlingAgainStartsOver() throws InterruptedException {
        Crawler crawler = Fixtures.fullCrawl();
        String first = Report.build(crawler);
        crawler.crawl(List.of(SEED));
        assertEquals(first, Report.build(crawler));
    }

    @Test
    void acceptsSeveralSeedsAndIgnoresRepeats() throws InterruptedException {
        FakeFetcher fetcher = new FakeFetcher()
                .page("http://a.test/", links("http://b.test/two"))
                .page("http://b.test/", "")
                .page("http://b.test/two", "");
        Crawler crawler = crawl(fetcher, 5, 9, "http://a.test/", "http://b.test/", "http://a.test/");
        assertEquals(List.of("http://a.test/", "http://b.test/", "http://b.test/two"), crawler.fetched());
        assertEquals(1, fetcher.count("http://a.test/robots.txt"));
        assertEquals(1, fetcher.count("http://b.test/robots.txt"));
    }

    @Test
    void collectionsCannotBeModified() throws InterruptedException {
        Crawler crawler = Fixtures.fullCrawl();
        assertThrows(UnsupportedOperationException.class, () -> crawler.fetched().clear());
        assertThrows(UnsupportedOperationException.class, () -> crawler.failed().clear());
        assertThrows(UnsupportedOperationException.class, () -> crawler.queued().clear());
        assertThrows(UnsupportedOperationException.class, () -> crawler.graph().get(SEED).clear());
    }
}
