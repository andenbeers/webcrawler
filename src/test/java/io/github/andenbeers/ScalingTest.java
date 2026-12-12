package io.github.andenbeers;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ScalingTest {

    private static final int LINKS = 6;

    private static String page(int i) {
        return "http://big.test/p" + i;
    }

    private static FakeFetcher site(int pages) {
        FakeFetcher fetcher = new FakeFetcher();
        for (int i = 0; i < pages; i++) {
            String[] links = new String[LINKS];
            for (int j = 0; j < LINKS; j++) {
                links[j] = "/p" + ((i + j + 1) % pages);
            }
            fetcher.page(page(i), FakeFetcher.links(links));
        }
        return fetcher;
    }

    @ParameterizedTest
    @ValueSource(ints = {100, 200, 400})
    void workGrowsWithPagesAndLinks(int pages) throws InterruptedException {
        FakeFetcher fetcher = site(pages);
        Crawler crawler = new Crawler(fetcher, pages, pages, 0);
        crawler.crawl(List.of(page(0)));
        assertEquals(pages + 1, fetcher.requests.size());
        assertEquals(pages, crawler.queued().size());
        assertEquals(pages * LINKS, crawler.graph().values().stream().mapToInt(List::size).sum());
        int repeats = crawler.duplicates().values().stream().mapToInt(Integer::intValue).sum();
        assertEquals(pages * LINKS - (pages - 1), repeats);
    }
}
