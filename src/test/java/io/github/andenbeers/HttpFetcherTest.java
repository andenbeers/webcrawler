package io.github.andenbeers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class HttpFetcherTest {

    private static final Duration SECONDS = Duration.ofSeconds(5);

    private LoopbackServer server;
    private final HttpFetcher fetcher = new HttpFetcher();

    @BeforeEach
    void start() throws IOException {
        server = new LoopbackServer();
    }

    @AfterEach
    void stop() {
        server.close();
    }

    private static byte[] bytes(String text) {
        return text.getBytes(StandardCharsets.UTF_8);
    }

    @Test
    void returnsBodyAndSendsUserAgent() throws Exception {
        server.respond("/ok", 200, "text/html", bytes("hello"));
        FetchResult result = fetcher.fetch(server.url("/ok"));
        assertEquals(200, result.status());
        assertEquals("hello", result.body());
        assertEquals("WebCrawlerClassProject/1.0", server.userAgents.get(0));
    }

    @Test
    void errorStatusesAreResultsNotExceptions() throws Exception {
        server.respond("/missing", 404, "text/html", bytes("no"));
        server.respond("/broken", 500, "text/html", bytes("no"));
        assertEquals(404, fetcher.fetch(server.url("/missing")).status());
        assertEquals(500, fetcher.fetch(server.url("/broken")).status());
        assertEquals(2, server.paths.size());
    }

    @Test
    void followsRedirects() throws Exception {
        server.respond("/ok", 200, "text/html", bytes("hello"));
        server.redirect("/old", server.url("/ok"));
        FetchResult result = fetcher.fetch(server.url("/old"));
        assertEquals(server.url("/ok"), result.finalUrl());
        assertTrue(result.isRedirected());
        assertEquals("hello", result.body());
    }

    @Test
    void redirectLoopEndsWithAResult() throws Exception {
        server.redirect("/loop", server.url("/loop"));
        assertEquals(302, fetcher.fetch(server.url("/loop")).status());
        assertTrue(server.paths.size() < 20);
    }

    @Test
    void refusedConnectionIsAnIOException() throws IOException {
        LoopbackServer gone = new LoopbackServer();
        String url = gone.url("/x");
        gone.close();
        assertThrows(IOException.class, () -> fetcher.fetch(url));
    }

    @Test
    void slowResponseTimesOut() {
        server.slow("/slow", 3000);
        HttpFetcher impatient = new HttpFetcher("test", SECONDS, Duration.ofMillis(300));
        assertThrows(HttpTimeoutException.class, () -> impatient.fetch(server.url("/slow")));
    }

    @Test
    void oversizedBodyIsRejected() {
        server.respond("/big", 200, "text/html", new byte[2000]);
        HttpFetcher small = new HttpFetcher("test", SECONDS, SECONDS, 1000);
        assertThrows(IOException.class, () -> small.fetch(server.url("/big")));
    }

    @Test
    void nonTextBodyIsDiscarded() throws Exception {
        server.respond("/image", 200, "image/png", new byte[] {1, 2, 3});
        FetchResult result = fetcher.fetch(server.url("/image"));
        assertEquals(200, result.status());
        assertEquals("", result.body());
    }

    @Test
    void usesTheDeclaredCharset() throws Exception {
        server.respond("/latin", 200, "text/html; charset=ISO-8859-1",
                "café".getBytes(StandardCharsets.ISO_8859_1));
        server.respond("/odd", 200, "text/html; charset=nonsense", bytes("café"));
        assertEquals("café", fetcher.fetch(server.url("/latin")).body());
        assertEquals("café", fetcher.fetch(server.url("/odd")).body());
    }

    @Test
    void badUrlsAreIOExceptions() {
        assertThrows(IOException.class, () -> fetcher.fetch("http://bad host/"));
        assertThrows(IOException.class, () -> fetcher.fetch("ftp://127.0.0.1/x"));
        assertThrows(IOException.class, () -> fetcher.fetch(null));
    }

    @Test
    void rejectsBadSettings() {
        assertThrows(IllegalArgumentException.class, () -> new HttpFetcher(" ", SECONDS, SECONDS));
        assertThrows(IllegalArgumentException.class, () -> new HttpFetcher("a", Duration.ZERO, SECONDS));
        assertThrows(IllegalArgumentException.class, () -> new HttpFetcher("a", SECONDS, null));
        assertThrows(IllegalArgumentException.class, () -> new HttpFetcher("a", SECONDS, SECONDS, 0));
    }
}
