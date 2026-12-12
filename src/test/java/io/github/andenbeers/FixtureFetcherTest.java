package io.github.andenbeers;

import static io.github.andenbeers.Fixtures.url;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class FixtureFetcherTest {

    private final FixtureFetcher fetcher = new FixtureFetcher(Fixtures.SITE);

    @Test
    void servesAnExistingPage() throws IOException {
        FetchResult result = fetcher.fetch(url("/about.html"));
        assertEquals(200, result.status());
        assertEquals(Fixtures.html("about.html"), result.body());
    }

    @Test
    void servesNestedPagesAndIndex() throws IOException {
        assertEquals(Fixtures.html("products/item1.html"), fetcher.fetch(url("/products/item1.html")).body());
        assertEquals(Fixtures.html("index.html"), fetcher.fetch(url("/")).body());
        assertEquals(Fixtures.html("index.html"), fetcher.fetch("http://FIXTURE.TEST/index.html").body());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "http://fixture.test/missing.html",
            "http://fixture.test/products/",
            "http://fixture.test/products",
            "http://fixture.test/../../pom.xml",
            "http://fixture.test/%2e%2e/pom.xml",
            "http://fixture.test/%5C..%5C..%5C..%5Cpom.xml",
            "http://fixture.test/a%3Ab",
            "https://www.example.org/"
    })
    void answers404(String target) throws IOException {
        FetchResult result = fetcher.fetch(target);
        assertEquals(404, result.status());
        assertEquals("", result.body());
    }

    @Test
    void redirectPageIsANormalPage() throws IOException {
        FetchResult result = fetcher.fetch(url("/redirect.html"));
        assertEquals(200, result.status());
        assertFalse(result.isRedirected());
    }

    @Test
    void malformedUrlIsAnIOException() {
        assertThrows(IOException.class, () -> fetcher.fetch("http://bad host/"));
        assertThrows(IOException.class, () -> fetcher.fetch(null));
    }

    @Test
    void missingFolderIsRejected(@TempDir Path dir) {
        assertThrows(IllegalArgumentException.class, () -> new FixtureFetcher(dir.resolve("nope")));
        assertThrows(IllegalArgumentException.class, () -> new FixtureFetcher(null));
    }

    @Test
    void badEncodingDoesNotThrow(@TempDir Path dir) throws IOException {
        Files.write(dir.resolve("bad.html"), new byte[] {'o', 'k', (byte) 0xC3, (byte) 0x28});
        FetchResult result = new FixtureFetcher(dir).fetch(url("/bad.html"));
        assertEquals(200, result.status());
        assertEquals("ok�(", result.body());
    }
}
