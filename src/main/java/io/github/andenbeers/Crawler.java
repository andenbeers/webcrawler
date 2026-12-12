package io.github.andenbeers;

import java.io.IOException;
import java.net.URI;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Queue;
import java.util.Set;
import java.util.concurrent.TimeUnit;

public final class Crawler {

    public static final int MAX_ATTEMPTS = 3;

    private final Fetcher fetcher;
    private final int maxDepth;
    private final int maxPages;
    private final long delayNanos;
    private Long lastFetchNanos;

    private final Queue<String> frontier = new ArrayDeque<>();
    private final Map<String, RobotsRules> robots = new HashMap<>();
    private final Set<String> robotsUnavailable = new HashSet<>();
    private final Set<String> redirectTargets = new HashSet<>();
    private final Set<String> discovered = new LinkedHashSet<>();
    private final Set<String> queued = new LinkedHashSet<>();
    private final List<String> fetched = new ArrayList<>();
    private final Map<String, String> failed = new LinkedHashMap<>();
    private final Map<String, String> skipped = new LinkedHashMap<>();
    private final Map<String, Integer> duplicates = new LinkedHashMap<>();
    private final Map<String, Integer> depths = new HashMap<>();
    private final Map<String, List<String>> graph = new LinkedHashMap<>();
    private final Map<String, PageInfo> pages = new LinkedHashMap<>();

    public Crawler(Fetcher fetcher, int maxDepth, int maxPages, long delayMillis) {
        this.fetcher = Objects.requireNonNull(fetcher, "fetcher");
        if (maxDepth < 0) {
            throw new IllegalArgumentException("Max depth cannot be negative: " + maxDepth);
        }
        if (maxPages < 1) {
            throw new IllegalArgumentException("Max pages must be at least 1: " + maxPages);
        }
        if (delayMillis < 0) {
            throw new IllegalArgumentException("Delay cannot be negative: " + delayMillis);
        }
        this.maxDepth = maxDepth;
        this.maxPages = maxPages;
        this.delayNanos = TimeUnit.MILLISECONDS.toNanos(delayMillis);
    }

    public void crawl(List<String> seeds) throws InterruptedException {
        List<String> urls = normalizeSeeds(seeds);
        reset();

        for (String url : urls) {
            String host = UrlNormalizer.hostOf(url);
            if (!robots.containsKey(host)) {
                loadRobots(url, host);
            }
            if (discovered.add(url)) {
                if (allowedByRobots(url)) {
                    enqueue(url, 0);
                } else {
                    skipped.put(url, robotsReason(url));
                }
            }
        }

        while (!frontier.isEmpty()) {
            process(frontier.poll());
        }
    }

    private void process(String url) throws InterruptedException {
        if (redirectTargets.contains(url)) {
            duplicates.merge(url, 1, Integer::sum);
            return;
        }

        FetchResult result;
        try {
            result = fetchWithRetries(url);
        } catch (IOException | RuntimeException e) {
            failed.put(url, "error: " + describe(e));
            return;
        }
        if (!result.isSuccess()) {
            failed.put(url, "status " + result.status());
            return;
        }

        String base = url;
        if (result.isRedirected()) {
            String target = UrlNormalizer.normalize(result.finalUrl());
            if (target == null || !robots.containsKey(UrlNormalizer.hostOf(target))) {
                failed.put(url, "redirected to another domain");
                return;
            }
            if (!allowedByRobots(target)) {
                failed.put(url, "redirected to a page blocked by robots.txt");
                return;
            }
            if (!target.equals(url)) {
                if (pages.containsKey(target) || redirectTargets.contains(target)) {
                    duplicates.merge(url, 1, Integer::sum);
                    return;
                }
                redirectTargets.add(target);
            }
            base = target;
        }

        int depth = depths.get(url);
        fetched.add(url);
        pages.put(url, new PageInfo(url, depth, result.status(),
                PageParser.title(result.body()), PageParser.summary(result.body())));

        List<String> links = List.copyOf(LinkExtractor.extract(result.body(), base));
        graph.put(url, links);
        for (String link : links) {
            visit(link, depth + 1);
        }
    }

    private List<String> normalizeSeeds(List<String> seeds) {
        if (seeds == null || seeds.isEmpty()) {
            throw new IllegalArgumentException("At least one seed URL is required");
        }
        List<String> urls = new ArrayList<>();
        for (String seed : seeds) {
            String url = UrlNormalizer.normalize(seed);
            if (url == null) {
                throw new IllegalArgumentException("Not a valid http(s) URL: " + seed);
            }
            urls.add(url);
        }
        return urls;
    }

    private void reset() {
        frontier.clear();
        robots.clear();
        robotsUnavailable.clear();
        redirectTargets.clear();
        discovered.clear();
        queued.clear();
        fetched.clear();
        failed.clear();
        skipped.clear();
        duplicates.clear();
        depths.clear();
        graph.clear();
        pages.clear();
    }

    private void loadRobots(String url, String host) throws InterruptedException {
        String text = robotsText(URI.create(url).resolve("/robots.txt").toString());
        if (text == null) {
            robotsUnavailable.add(host);
            text = "User-agent: *\nDisallow: /";
        }
        robots.put(host, new RobotsRules(text));
    }

    private String robotsText(String robotsUrl) throws InterruptedException {
        try {
            FetchResult result = fetchWithRetries(robotsUrl);
            if (result.status() >= 500 || result.status() == 429) {
                return null;
            }
            return result.isSuccess() ? result.body() : "";
        } catch (IOException | RuntimeException e) {
            return null;
        }
    }

    private boolean allowedByRobots(String url) {
        return robots.get(UrlNormalizer.hostOf(url)).allows(URI.create(url).getPath());
    }

    private String robotsReason(String url) {
        return robotsUnavailable.contains(UrlNormalizer.hostOf(url)) ? "robots.txt unavailable" : "robots.txt";
    }

    private FetchResult fetchWithRetries(String url) throws IOException, InterruptedException {
        int attempt = 1;
        while (true) {
            try {
                FetchResult result = politeFetch(url);
                if (result == null) {
                    throw new IOException("No response");
                }
                if (attempt >= MAX_ATTEMPTS || !isRetryable(result.status())) {
                    return result;
                }
            } catch (IOException e) {
                if (attempt >= MAX_ATTEMPTS) {
                    throw e;
                }
            }
            attempt++;
        }
    }

    private static boolean isRetryable(int status) {
        return status == 429 || status == 500 || status == 502 || status == 503 || status == 504;
    }

    private FetchResult politeFetch(String url) throws IOException, InterruptedException {
        if (Thread.interrupted()) {
            throw new InterruptedException();
        }
        if (lastFetchNanos != null) {
            long waitNanos = delayNanos - (System.nanoTime() - lastFetchNanos);
            if (waitNanos > 0) {
                TimeUnit.NANOSECONDS.sleep(waitNanos);
            }
        }
        lastFetchNanos = System.nanoTime();
        return fetcher.fetch(url);
    }

    private static String describe(Exception e) {
        String name = e.getClass().getSimpleName();
        return e.getMessage() == null ? name : name + ": " + e.getMessage();
    }

    private void visit(String link, int depth) {
        if (redirectTargets.contains(link) || !discovered.add(link)) {
            duplicates.merge(link, 1, Integer::sum);
        } else if (!robots.containsKey(UrlNormalizer.hostOf(link))) {
            skipped.put(link, "other domain");
        } else if (!allowedByRobots(link)) {
            skipped.put(link, robotsReason(link));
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
        return Collections.unmodifiableSet(discovered);
    }

    public Set<String> queued() {
        return Collections.unmodifiableSet(queued);
    }

    public List<String> fetched() {
        return Collections.unmodifiableList(fetched);
    }

    public Map<String, String> failed() {
        return Collections.unmodifiableMap(failed);
    }

    public Map<String, String> skipped() {
        return Collections.unmodifiableMap(skipped);
    }

    public Map<String, Integer> duplicates() {
        return Collections.unmodifiableMap(duplicates);
    }

    public Map<String, Integer> depths() {
        return Collections.unmodifiableMap(depths);
    }

    public Map<String, List<String>> graph() {
        return Collections.unmodifiableMap(graph);
    }

    public Map<String, PageInfo> pages() {
        return Collections.unmodifiableMap(pages);
    }
}
