package io.github.andenbeers;

import static io.github.andenbeers.FakeFetcher.links;
import static io.github.andenbeers.Fixtures.SEED;
import static io.github.andenbeers.Fixtures.url;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class RateLimitTest {

    private static final long DELAY = 60;
    private static final long TOLERANCE_NANOS = 5_000_000;

    private static FakeFetcher site() {
        return new FakeFetcher()
                .page(SEED, links("a", "b", "a", "https://other.test/"))
                .page(url("/a"), "")
                .page(url("/b"), "");
    }

    private static FakeFetcher crawl(FakeFetcher fetcher, long delay) throws InterruptedException {
        new Crawler(fetcher, 9, 9, delay).crawl(List.of(SEED));
        return fetcher;
    }

    private static void assertSpaced(FakeFetcher fetcher) {
        for (int i = 1; i < fetcher.times.size(); i++) {
            long gap = fetcher.times.get(i) - fetcher.times.get(i - 1);
            assertTrue(gap >= DELAY * 1_000_000 - TOLERANCE_NANOS, "gap " + gap);
        }
    }

    @Test
    void waitsBetweenEveryRequestIncludingRobots() throws InterruptedException {
        long start = System.nanoTime();
        FakeFetcher fetcher = crawl(site(), DELAY);
        assertEquals(url("/robots.txt"), fetcher.requests.get(0));
        assertEquals(4, fetcher.requests.size());
        assertSpaced(fetcher);
        assertTrue(System.nanoTime() - start >= 3 * DELAY * 1_000_000 - TOLERANCE_NANOS);
    }

    @Test
    void retriesAreSpacedToo() throws InterruptedException {
        FakeFetcher fetcher = crawl(new FakeFetcher().status(SEED, 503), DELAY);
        assertEquals(4, fetcher.requests.size());
        assertSpaced(fetcher);
    }

    @Test
    void firstRequestIsNotDelayed() {
        FakeFetcher fetcher = new FakeFetcher().on(url("/robots.txt"), u -> {
            throw new InterruptedException();
        });
        long start = System.nanoTime();
        assertThrows(InterruptedException.class, () -> crawl(fetcher, 60_000));
        assertTrue(System.nanoTime() - start < 5_000_000_000L);
    }

    @Test
    void delayDoesNotChangeWhatIsCrawled() throws InterruptedException {
        assertEquals(crawl(site(), 0).requests, crawl(site(), 5).requests);
    }

    @Test
    void offlineFixtureCrawlIsFast() throws InterruptedException {
        long start = System.nanoTime();
        Fixtures.fullCrawl();
        assertTrue(System.nanoTime() - start < 5_000_000_000L);
    }

    @Test
    void interruptStopsTheWait() {
        Thread.currentThread().interrupt();
        assertThrows(InterruptedException.class, () -> crawl(site(), 60_000));
    }
}
