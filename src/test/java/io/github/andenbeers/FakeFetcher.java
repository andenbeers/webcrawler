package io.github.andenbeers;

import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

final class FakeFetcher implements Fetcher {

    interface Reply {
        FetchResult reply(String url) throws IOException, InterruptedException;
    }

    final List<String> requests = new ArrayList<>();
    final List<Long> times = new ArrayList<>();

    private final Map<String, Deque<Reply>> replies = new HashMap<>();

    FakeFetcher page(String url, String body) {
        return on(url, u -> FetchResult.of(u, 200, body));
    }

    FakeFetcher status(String url, int status) {
        return on(url, u -> FetchResult.of(u, status, ""));
    }

    FakeFetcher error(String url) {
        return on(url, u -> {
            throw new IOException("boom");
        });
    }

    FakeFetcher redirect(String url, String target, String body) {
        return on(url, u -> new FetchResult(u, target, 200, body));
    }

    FakeFetcher on(String url, Reply reply) {
        replies.computeIfAbsent(url, k -> new ArrayDeque<>()).add(reply);
        return this;
    }

    int count(String url) {
        return Collections.frequency(requests, url);
    }

    @Override
    public FetchResult fetch(String url) throws IOException, InterruptedException {
        requests.add(url);
        times.add(System.nanoTime());
        Deque<Reply> queue = replies.get(url);
        if (queue == null) {
            return FetchResult.of(url, 404, "");
        }
        Reply reply = queue.size() > 1 ? queue.poll() : queue.peek();
        return reply.reply(url);
    }

    static String links(String... hrefs) {
        StringBuilder sb = new StringBuilder();
        for (String href : hrefs) {
            sb.append("<a href=\"").append(href).append("\">x</a>");
        }
        return sb.toString();
    }
}
