package io.github.andenbeers;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class LinkExtractor {

    private LinkExtractor() { }

    private static final Pattern HREF = Pattern.compile(
            "<a\\b[^>]*?(?<![\\w-])href\\s*=\\s*(?:\"([^\"]*)\"|'([^']*)'|([^\\s>]+))",
            Pattern.CASE_INSENSITIVE);

    public static List<String> extract(String html, String pageUrl) {
        List<String> links = new ArrayList<>();
        if (html == null || pageUrl == null) {
            return links;
        }

        Matcher m = HREF.matcher(html);
        while (m.find()) {
            String raw = firstNonNull(m.group(1), m.group(2), m.group(3));
            raw = raw.replace("&amp;", "&");
            String url = UrlNormalizer.resolve(pageUrl, raw);
            if (url != null) {
                links.add(url);
            }
        }
        return links;
    }

    private static String firstNonNull(String a, String b, String c) {
        if (a != null) return a;
        if (b != null) return b;
        return c;
    }
}
