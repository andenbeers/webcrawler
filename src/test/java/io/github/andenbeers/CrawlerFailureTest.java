package io.github.andenbeers;

import static io.github.andenbeers.FakeFetcher.links;
import static io.github.andenbeers.Fixtures.SEED;
import static io.github.andenbeers.Fixtures.url;
import static io.github.andenbeers.Fixtures.urls;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class CrawlerFailureTest {

    private static Crawler crawl(FakeFetcher fetcher) throws InterruptedException {
        Crawler crawler = new Crawler(fetcher, 9, 99, 0);
        crawler.crawl(List.of(SEED));
        return crawler;
    }

    @Test
    void oneNetworkErrorDoesNotStopTheCrawl() throws InterruptedException {
        FakeFetcher fetcher = new FakeFetcher()
                .page(SEED, links("a", "b"))
                .error(url("/a"))
                .page(url("/b"), "");
        Crawler crawler = crawl(fetcher);
        assertEquals("error: IOException: boom", crawler.failed().get(url("/a")));
        assertEquals(urls("/index.html", "/b"), crawler.fetched());
        assertEquals(Crawler.MAX_ATTEMPTS, fetcher.count(url("/a")));
    }

    @Test
    void retriesUntilItWorks() throws InterruptedException {
        FakeFetcher fetcher = new FakeFetcher().error(SEED).status(SEED, 503).page(SEED, "");
        Crawler crawler = crawl(fetcher);
        assertEquals(List.of(SEED), crawler.fetched());
        assertEquals(3, fetcher.count(SEED));
        assertTrue(crawler.failed().isEmpty());
    }

    @ParameterizedTest
    @ValueSource(ints = {429, 500, 502, 503, 504})
    void retriesTemporaryStatuses(int status) throws InterruptedException {
        FakeFetcher fetcher = new FakeFetcher().status(SEED, status);
        assertEquals("status " + status, crawl(fetcher).failed().get(SEED));
        assertEquals(Crawler.MAX_ATTEMPTS, fetcher.count(SEED));
    }

    @ParameterizedTest
    @ValueSource(ints = {301, 403, 404, 410, 501})
    void doesNotRetryPermanentStatuses(int status) throws InterruptedException {
        FakeFetcher fetcher = new FakeFetcher().status(SEED, status);
        assertEquals("status " + status, crawl(fetcher).failed().get(SEED));
        assertEquals(1, fetcher.count(SEED));
    }

    @Test
    void brokenFetcherIsRecordedAsFailure() throws InterruptedException {
        FakeFetcher fetcher = new FakeFetcher()
                .page(SEED, links("a", "b"))
                .on(url("/a"), u -> {
                    throw new IllegalStateException("bug");
                })
                .on(url("/b"), u -> null);
        Crawler crawler = crawl(fetcher);
        assertEquals("error: IllegalStateException: bug", crawler.failed().get(url("/a")));
        assertEquals("error: IOException: No response", crawler.failed().get(url("/b")));
    }

    @Test
    void missingRobotsAllowsEverything() throws InterruptedException {
        FakeFetcher fetcher = new FakeFetcher().page(SEED, links("private/x")).page(url("/private/x"), "");
        assertEquals(2, crawl(fetcher).fetched().size());
    }

    @Test
    void robotsServerErrorBlocksTheHost() throws InterruptedException {
        FakeFetcher fetcher = new FakeFetcher().status(url("/robots.txt"), 500).page(SEED, "");
        Crawler crawler = crawl(fetcher);
        assertEquals("robots.txt unavailable", crawler.skipped().get(SEED));
        assertEquals(0, fetcher.count(SEED));
    }

    @Test
    void robotsNetworkErrorBlocksTheHost() throws InterruptedException {
        FakeFetcher fetcher = new FakeFetcher().error(url("/robots.txt")).page(SEED, "");
        assertEquals("robots.txt unavailable", crawl(fetcher).skipped().get(SEED));
        assertEquals(Crawler.MAX_ATTEMPTS, fetcher.requests.size());
    }

    @Test
    void disallowedSeedIsSkipped() throws InterruptedException {
        FakeFetcher fetcher = new FakeFetcher()
                .page(url("/robots.txt"), "User-agent: *\nDisallow: /index")
                .page(SEED, "");
        assertEquals("robots.txt", crawl(fetcher).skipped().get(SEED));
        assertEquals(0, fetcher.count(SEED));
    }

    @Test
    void redirectToAnotherDomainIsNotParsed() throws InterruptedException {
        FakeFetcher fetcher = new FakeFetcher().redirect(SEED, "https://other.test/", links("x"));
        Crawler crawler = crawl(fetcher);
        assertEquals("redirected to another domain", crawler.failed().get(SEED));
        assertTrue(crawler.pages().isEmpty());
    }

    @Test
    void redirectToBlockedPageIsNotParsed() throws InterruptedException {
        FakeFetcher fetcher = new FakeFetcher()
                .page(url("/robots.txt"), "User-agent: *\nDisallow: /no/")
                .redirect(SEED, url("/no/x"), "");
        assertEquals("redirected to a page blocked by robots.txt", crawl(fetcher).failed().get(SEED));
    }

    @Test
    void linksResolveAgainstTheRedirectTarget() throws InterruptedException {
        FakeFetcher fetcher = new FakeFetcher()
                .redirect(SEED, url("/moved/here.html"), links("next.html", "here.html"))
                .page(url("/moved/next.html"), "");
        Crawler crawler = crawl(fetcher);
        assertEquals(urls("/index.html", "/moved/next.html"), crawler.fetched());
        assertEquals(1, crawler.duplicates().get(url("/moved/here.html")));
        assertEquals(0, fetcher.count(url("/moved/here.html")));
    }

    @Test
    void redirectTargetAlreadyQueuedIsNotFetchedTwice() throws InterruptedException {
        FakeFetcher fetcher = new FakeFetcher()
                .page(SEED, links("a", "b"))
                .redirect(url("/a"), url("/b"), "")
                .page(url("/b"), "");
        Crawler crawler = crawl(fetcher);
        assertEquals(urls("/index.html", "/a"), crawler.fetched());
        assertEquals(0, fetcher.count(url("/b")));
    }

    @Test
    void redirectToAFetchedPageIsADuplicate() throws InterruptedException {
        FakeFetcher fetcher = new FakeFetcher()
                .page(SEED, links("a"))
                .redirect(url("/a"), SEED, "");
        Crawler crawler = crawl(fetcher);
        assertEquals(List.of(SEED), crawler.fetched());
        assertEquals(1, crawler.duplicates().get(url("/a")));
    }

    @Test
    void rejectsBadSettings() {
        FakeFetcher fetcher = new FakeFetcher();
        assertThrows(NullPointerException.class, () -> new Crawler(null, 1, 1, 0));
        assertThrows(IllegalArgumentException.class, () -> new Crawler(fetcher, -1, 1, 0));
        assertThrows(IllegalArgumentException.class, () -> new Crawler(fetcher, 1, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> new Crawler(fetcher, 1, 1, -1));
    }

    @Test
    void rejectsBadSeeds() {
        Crawler crawler = new Crawler(new FakeFetcher(), 1, 1, 0);
        assertThrows(IllegalArgumentException.class, () -> crawler.crawl(null));
        assertThrows(IllegalArgumentException.class, () -> crawler.crawl(Collections.emptyList()));
        assertThrows(IllegalArgumentException.class, () -> crawler.crawl(Arrays.asList(SEED, null)));
        assertThrows(IllegalArgumentException.class, () -> crawler.crawl(List.of("mailto:a@b.c")));
        assertThrows(IllegalArgumentException.class, () -> crawler.crawl(List.of("http://bad host/")));
    }

    @Test
    void interruptDuringAFetchStopsTheCrawl() {
        FakeFetcher fetcher = new FakeFetcher().on(url("/robots.txt"), u -> {
            throw new InterruptedException();
        });
        assertThrows(InterruptedException.class, () -> crawl(fetcher));
    }

    @Test
    void anIOExceptionOnEveryPageStillFinishes() throws InterruptedException {
        FakeFetcher fetcher = new FakeFetcher().on(url("/robots.txt"), u -> FetchResult.of(u, 404, ""))
                .on(SEED, u -> {
                    throw new IOException();
                });
        assertEquals("error: IOException", crawl(fetcher).failed().get(SEED));
    }
}
