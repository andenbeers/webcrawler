package io.github.andenbeers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class UrlNormalizerTest {

    private static final String LIST = "http://fixture.test/products/list.html";

    @ParameterizedTest
    @CsvSource({
            "http://fixture.test/a.html#top, http://fixture.test/a.html",
            "HTTP://FIXTURE.TEST/a.html, http://fixture.test/a.html",
            "http://fixture.test:80/a.html, http://fixture.test/a.html",
            "https://fixture.test:443/a.html, https://fixture.test/a.html",
            "http://fixture.test:8080/a.html, http://fixture.test:8080/a.html",
            "http://fixture.test:443/a.html, http://fixture.test:443/a.html",
            "http://fixture.test, http://fixture.test/",
            "http://fixture.test/a/./b/../c.html, http://fixture.test/a/c.html",
            "http://fixture.test/../../x, http://fixture.test/x",
            "http://fixture.test/products/, http://fixture.test/products/",
            "http://fixture.test/products/., http://fixture.test/products/",
            "http://fixture.test/products/.., http://fixture.test/",
            "http://fixture.test/a%20b.html, http://fixture.test/a%20b.html",
            "http://fixture.test/a%2Fb.html, http://fixture.test/a/b.html"
    })
    void normalizes(String input, String expected) {
        assertEquals(expected, UrlNormalizer.normalize(input));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "HTTP://FIXTURE.TEST:80/a/./b/../c.html?q=1#x",
            "http://fixture.test",
            "http://fixture.test/a%20b.html"
    })
    void normalizingTwiceChangesNothing(String input) {
        String once = UrlNormalizer.normalize(input);
        assertEquals(once, UrlNormalizer.normalize(once));
    }

    @Test
    void queryIsDroppedUnlessKept() {
        String url = "http://fixture.test/products/item1.html?ref=list";
        assertEquals("http://fixture.test/products/item1.html", UrlNormalizer.normalize(url));
        assertEquals(url, UrlNormalizer.normalize(url, true));
        assertNotEquals(UrlNormalizer.normalize("http://fixture.test/products/item1.html", true),
                UrlNormalizer.normalize(url, true));
    }

    @ParameterizedTest
    @CsvSource({
            "item1.html, http://fixture.test/products/item1.html",
            "./, http://fixture.test/products/",
            "../, http://fixture.test/",
            "../about.html, http://fixture.test/about.html",
            "/index.html, http://fixture.test/index.html",
            "//other.test/x, http://other.test/x",
            "my page.html, http://fixture.test/products/my%20page.html",
            "?page=2, http://fixture.test/products/list.html",
            "#section, http://fixture.test/products/list.html",
            "#, http://fixture.test/products/list.html"
    })
    void resolvesAgainstThePage(String href, String expected) {
        assertEquals(expected, UrlNormalizer.resolve(LIST, href));
    }

    @Test
    void emptyHrefIsThePageItself() {
        assertEquals(LIST, UrlNormalizer.resolve(LIST, "  "));
    }

    @Test
    void relativeLinkAgainstBareHost() {
        assertEquals("http://fixture.test/a.html", UrlNormalizer.resolve("http://fixture.test", "a.html"));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "mailto:team@fixture.test",
            "tel:+15550100",
            "javascript:void(0)",
            "ftp://fixture.test/file",
            "data:text/plain,hi",
            "http://bad host/",
            "http://[bad",
            "http://fixture.test:99999/",
            "http://under_score.test/",
            "relative/only.html",
            ""
    })
    void unusableUrlsReturnNull(String url) {
        assertNull(UrlNormalizer.normalize(url));
    }

    @Test
    void nullAndMalformedInputDoNotThrow() {
        assertNull(UrlNormalizer.normalize(null));
        assertNull(UrlNormalizer.resolve(null, "a.html"));
        assertNull(UrlNormalizer.resolve(LIST, null));
        assertNull(UrlNormalizer.resolve(LIST, "http://[bad"));
        assertNull(UrlNormalizer.resolve("http://bad host/", "a.html"));
        assertNull(UrlNormalizer.hostOf(null));
        assertNull(UrlNormalizer.hostOf("http://bad host/"));
        assertNull(UrlNormalizer.hostOf("mailto:x@y.z"));
        assertEquals("/", UrlNormalizer.cleanPath(null));
    }

    @Test
    void hostsAreComparedWithoutCaseOrPort() {
        assertEquals("fixture.test", UrlNormalizer.hostOf("http://Fixture.TEST/a"));
        assertTrue(UrlNormalizer.sameHost("http://fixture.test/a", "https://FIXTURE.test:8443/b"));
        assertFalse(UrlNormalizer.sameHost("http://fixture.test/", "http://www.fixture.test/"));
        assertFalse(UrlNormalizer.sameHost("http://fixture.test/", "http://other.test/"));
        assertFalse(UrlNormalizer.sameHost("mailto:a@b.c", "mailto:a@b.c"));
    }
}
