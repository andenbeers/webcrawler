package io.github.andenbeers;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Locale;

public final class UrlNormalizer {

    private static final int MAX_PORT = 65535;

    private UrlNormalizer() { }

    public static String resolve(String pageUrl, String href) {
        if (pageUrl == null || href == null) {
            return null;
        }
        String link = href.trim().replace(" ", "%20");

        if (link.isEmpty() || link.startsWith("#") || link.startsWith("?")) {
            return normalize(pageUrl);
        }

        try {
            URI base = new URI(pageUrl.trim());
            if (base.getRawPath() != null && base.getRawPath().isEmpty()) {
                base = base.resolve("/");
            }
            return normalize(base.resolve(new URI(link)).toString());
        } catch (URISyntaxException e) {
            return null;
        }
    }

    public static String normalize(String url) {
        return normalize(url, false);
    }

    public static String normalize(String url, boolean keepQuery) {
        if (url == null) {
            return null;
        }
        try {
            URI u = new URI(url.trim());

            String scheme = u.getScheme();
            String host = u.getHost();
            if (scheme == null || host == null) {
                return null;
            }
            scheme = scheme.toLowerCase(Locale.ROOT);
            if (!scheme.equals("http") && !scheme.equals("https")) {
                return null;
            }
            host = host.toLowerCase(Locale.ROOT);

            int port = u.getPort();
            if (port > MAX_PORT) {
                return null;
            }
            if ((scheme.equals("http") && port == 80) || (scheme.equals("https") && port == 443)) {
                port = -1;
            }

            String path = cleanPath(u.getPath());
            String query = keepQuery ? u.getQuery() : null;

            return new URI(scheme, null, host, port, path, query, null).toString();
        } catch (URISyntaxException e) {
            return null;
        }
    }

    static String cleanPath(String path) {
        if (path == null || path.isEmpty()) {
            return "/";
        }
        Deque<String> stack = new ArrayDeque<>();
        for (String segment : path.split("/")) {
            if (segment.isEmpty() || segment.equals(".")) {
                continue;
            }
            if (segment.equals("..")) {
                if (!stack.isEmpty()) {
                    stack.removeLast();
                }
            } else {
                stack.addLast(segment);
            }
        }

        StringBuilder sb = new StringBuilder();
        for (String segment : stack) {
            sb.append('/').append(segment);
        }
        if (sb.length() == 0) {
            return "/";
        }
        if (path.endsWith("/") || path.endsWith("/.") || path.endsWith("/..")) {
            sb.append('/');
        }
        return sb.toString();
    }

    public static String hostOf(String url) {
        if (url == null) {
            return null;
        }
        try {
            String host = new URI(url.trim()).getHost();
            return host == null ? null : host.toLowerCase(Locale.ROOT);
        } catch (URISyntaxException e) {
            return null;
        }
    }

    public static boolean sameHost(String a, String b) {
        String host = hostOf(a);
        return host != null && host.equals(hostOf(b));
    }
}
