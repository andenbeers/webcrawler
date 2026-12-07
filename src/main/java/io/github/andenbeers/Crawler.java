package io.github.andenbeers;

import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;

public final class Crawler {

    private final Fetcher fetcher;
    private final int maxDepth;
    private final int maxPages;
    private final long delayMillis;
    private long lastFetchNanos;

    private final Queue<String> frontier = new ArrayDeque<>();
    private final Map<String, RobotsRules> robots = new HashMap<>();
    private final Set<String> discovered = new LinkedHashSet<>();
    private final Set<String> queued = new LinkedHashSet<>();
    private final List<String> fetched = new ArrayList<>();
    private final Map<String, Integer> failed = new LinkedHashMap<>();
    private final Map<String, String> skipped = new LinkedHashMap<>();
    private final Map<String, Integer> duplicates = new LinkedHashMap<>();
    private final Map<String, Integer> depths = new HashMap<>();
    private final Map<String, List<String>> graph = new LinkedHashMap<>();
    private final Map<String, PageInfo> pages = new LinkedHashMap<>();

    public Crawler(Fetcher fetcher, int maxDepth, int maxPages, long delayMillis) {
        this.fetcher = fetcher;
        this.maxDepth = maxDepth;
        this.maxPages = maxPages;
        this.delayMillis = delayMillis;
        this.lastFetchNanos = System.nanoTime() - delayMillis * 1_000_000L;
    }

    public void crawl(List<String> seeds) throws IOException, InterruptedException, URISyntaxException {
        for (String seed : seeds) {
            String url = UrlNormalizer.normalize(seed);
            String host = UrlNormalizer.hostOf(url);
            if (!robots.containsKey(host)) {
                robots.put(host, loadRobots(url));
            }
            if (discovered.add(url)) {
                enqueue(url, 0);
            }
        }

        while (!frontier.isEmpty()) {
            String url = frontier.poll();
            FetchResult result = politeFetch(url);
            if (!result.isSuccess()) {
                failed.put(url, result.status());
                continue;
            }
            fetched.add(url);
            pages.put(url, new PageInfo(url, depths.get(url), result.status(),
                    PageParser.title(result.body()), PageParser.summary(result.body())));

            List<String> links = LinkExtractor.extract(result.body(), url);
            graph.put(url, links);
            for (String link : links) {
                visit(link, depths.get(url) + 1);
            }
        }
    }

    private RobotsRules loadRobots(String url) throws IOException, InterruptedException, URISyntaxException {
        URI u = new URI(url);
        String robotsUrl = new URI(u.getScheme(), null, u.getHost(), u.getPort(), "/robots.txt", null, null).toString();
        FetchResult result = politeFetch(robotsUrl);
        return new RobotsRules(result.isSuccess() ? result.body() : "");
    }

    private FetchResult politeFetch(String url) throws IOException, InterruptedException {
        long elapsedMillis = (System.nanoTime() - lastFetchNanos) / 1_000_000L;
        long waitMillis = delayMillis - elapsedMillis;
        if (waitMillis > 0) {
            Thread.sleep(waitMillis);
        }
        lastFetchNanos = System.nanoTime();
        return fetcher.fetch(url);
    }

    private void visit(String link, int depth) throws URISyntaxException {
        String host = UrlNormalizer.hostOf(link);
        if (!discovered.add(link)) {
            duplicates.merge(link, 1, Integer::sum);
        } else if (!robots.containsKey(host)) {
            skipped.put(link, "other domain");
        } else if (!robots.get(host).allows(new URI(link).getPath())) {
            skipped.put(link, "robots.txt");
        } else if (depth > maxDepth) {
            skipped.put(link, "depth limit");
        } else if (queued.size() >= maxPages) {
            skipped.put(link, "page limit");
        } else {
            enqueue(link, depth);
        }
    }

    private void enqueue(String url, int depth) {
        queued.add(url);
        depths.put(url, depth);
        frontier.add(url);
    }

    public Set<String> discovered() {
        return discovered;
    }

    public Set<String> queued() {
        return queued;
    }

    public List<String> fetched() {
        return fetched;
    }

    public Map<String, Integer> failed() {
        return failed;
    }

    public Map<String, String> skipped() {
        return skipped;
    }

    public Map<String, Integer> duplicates() {
        return duplicates;
    }

    public Map<String, Integer> depths() {
        return depths;
    }

    public Map<String, List<String>> graph() {
        return graph;
    }

    public Map<String, PageInfo> pages() {
        return pages;
    }
}
