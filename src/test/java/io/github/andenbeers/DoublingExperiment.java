package io.github.andenbeers;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class DoublingExperiment {

    private static final int LINKS = 6;
    private static final int RUNS = 7;

    private DoublingExperiment() { }

    public static void main(String[] args) throws InterruptedException {
        for (int i = 0; i < 20; i++) {
            millis(1000, 2000);
        }

        System.out.println("Doubling pages (about 2000 characters each, " + LINKS + " links each)");
        System.out.println("pages      links      median ms  ratio");
        double previous = 0;
        for (int pages = 1000; pages <= 32000; pages *= 2) {
            double time = millis(pages, 2000);
            row(pages, pages * LINKS, time, previous);
            previous = time;
        }

        System.out.println();
        System.out.println("Doubling page size (2000 pages)");
        System.out.println("chars      links      median ms  ratio");
        previous = 0;
        for (int size = 2000; size <= 32000; size *= 2) {
            double time = millis(2000, size);
            row(size, 2000 * LINKS, time, previous);
            previous = time;
        }
    }

    private static void row(int size, int links, double time, double previous) {
        String ratio = previous == 0 ? "-" : String.format("%.2f", time / previous);
        System.out.printf("%-10d %-10d %-10.1f %s%n", size, links, time, ratio);
    }

    private static double millis(int pages, int size) throws InterruptedException {
        Map<String, String> site = site(pages, size);
        Fetcher fetcher = url -> FetchResult.of(url, 200, site.getOrDefault(url, ""));
        double[] times = new double[RUNS];
        for (int run = 0; run < RUNS; run++) {
            long start = System.nanoTime();
            Crawler crawler = new Crawler(fetcher, pages, pages, 0);
            crawler.crawl(List.of(url(0)));
            String report = Report.build(crawler);
            times[run] = (System.nanoTime() - start) / 1e6;
            if (crawler.fetched().size() != pages || report.isEmpty()) {
                throw new IllegalStateException("Crawl did not reach every page");
            }
        }
        Arrays.sort(times);
        return times[RUNS / 2];
    }

    private static Map<String, String> site(int pages, int size) {
        Map<String, String> site = new HashMap<>();
        for (int i = 0; i < pages; i++) {
            StringBuilder html = new StringBuilder("<title>Page " + i + "</title>");
            for (int j = 0; j < LINKS; j++) {
                html.append("<a href=\"/p").append((i + j + 1) % pages).append("\">x</a>");
            }
            while (html.length() < size) {
                html.append("<p>filler text</p>");
            }
            site.put(url(i), html.toString());
        }
        return site;
    }

    private static String url(int i) {
        return "http://big.test/p" + i;
    }
}
