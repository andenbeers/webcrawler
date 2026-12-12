package io.github.andenbeers;

import java.util.List;
import java.util.Map;
import java.util.Objects;

public final class Report {

    private Report() { }

    public static String build(Crawler crawler) {
        Objects.requireNonNull(crawler, "crawler");
        StringBuilder sb = new StringBuilder();

        int duplicateLinks = 0;
        for (int count : crawler.duplicates().values()) {
            duplicateLinks += count;
        }

        sb.append("CRAWL REPORT\n\n");
        sb.append("SUMMARY\n");
        sb.append("discovered: ").append(crawler.discovered().size()).append('\n');
        sb.append("queued: ").append(crawler.queued().size()).append('\n');
        sb.append("fetched: ").append(crawler.fetched().size()).append('\n');
        sb.append("skipped: ").append(crawler.skipped().size()).append('\n');
        sb.append("failed: ").append(crawler.failed().size()).append('\n');
        sb.append("duplicate links: ").append(duplicateLinks)
                .append(" (").append(crawler.duplicates().size()).append(" distinct URLs)\n\n");

        sb.append("PAGES (in fetch order)\n");
        int number = 1;
        for (PageInfo page : crawler.pages().values()) {
            List<String> links = crawler.graph().getOrDefault(page.url(), List.of());
            sb.append('\n').append(number++).append(". ").append(page.url()).append('\n');
            sb.append("   depth: ").append(page.depth()).append('\n');
            sb.append("   status: ").append(page.status()).append('\n');
            sb.append("   title: ").append(page.title()).append('\n');
            sb.append("   summary: ").append(page.summary()).append('\n');
            sb.append("   links (").append(links.size()).append("):\n");
            for (String link : links) {
                sb.append("     ").append(link).append('\n');
            }
        }

        sb.append("\nFAILED\n");
        for (Map.Entry<String, String> entry : crawler.failed().entrySet()) {
            sb.append(entry.getKey()).append("  ").append(entry.getValue()).append('\n');
        }

        sb.append("\nSKIPPED\n");
        for (Map.Entry<String, String> entry : crawler.skipped().entrySet()) {
            sb.append(entry.getKey()).append("  reason: ").append(entry.getValue()).append('\n');
        }

        sb.append("\nDUPLICATES\n");
        for (Map.Entry<String, Integer> entry : crawler.duplicates().entrySet()) {
            sb.append(entry.getKey()).append("  seen again ").append(entry.getValue()).append(" times\n");
        }

        return sb.toString();
    }
}
