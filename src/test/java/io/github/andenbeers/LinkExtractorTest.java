package io.github.andenbeers;

import static io.github.andenbeers.Fixtures.url;
import static io.github.andenbeers.Fixtures.urls;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.util.List;
import org.junit.jupiter.api.Test;

class LinkExtractorTest {

    private static final String PAGE = url("/dir/page.html");

    private static List<String> extract(String html) {
        return LinkExtractor.extract(html, PAGE);
    }

    @Test
    void readsEveryQuoteStyleAndCase() {
        assertEquals(urls("/dir/a", "/dir/b", "/dir/c", "/dir/d"),
                extract("<a href=\"a\">1</a><a href='b'>2</a><a href=c>3</a><A HREF=\"d\">4</A>"));
    }

    @Test
    void ignoresAnchorsWithoutRealHref() {
        assertTrue(extract("<a>x</a><a data-href=\"a\">y</a><a xhref=\"b\">z</a>").isEmpty());
    }

    @Test
    void allowsOtherAttributes() {
        assertEquals(urls("/dir/a"), extract("<a class=\"x\" href=\"a\" id=\"y\">t</a>"));
    }

    @Test
    void decodesAmpersand() {
        assertEquals(urls("/dir/a&b.html"), extract("<a href=\"a&amp;b.html\">t</a>"));
    }

    @Test
    void keepsDocumentOrderAndRepeats() {
        assertEquals(urls("/dir/b", "/dir/a", "/dir/b"), extract(FakeFetcher.links("b", "a", "b")));
    }

    @Test
    void emptyAndNullInputGiveNoLinks() {
        assertTrue(extract("").isEmpty());
        assertTrue(LinkExtractor.extract(null, PAGE).isEmpty());
        assertTrue(LinkExtractor.extract("<a href=a>", null).isEmpty());
    }

    @Test
    void oneBadLinkDoesNotLoseTheOthers() {
        assertEquals(urls("/dir/a", "/dir/b"), extract(FakeFetcher.links("a", "http://[bad", "b")));
    }

    @Test
    void emptyHrefIsASelfLink() {
        assertEquals(List.of(PAGE), extract("<a href=\"\">t</a>"));
    }

    @Test
    void returnsOtherDomains() {
        assertEquals(List.of("https://www.example.org/"), extract(FakeFetcher.links("https://www.example.org/")));
    }

    @Test
    void findsLinksInMalformedPage() throws IOException {
        assertEquals(urls("/blog/post2.html", "/about.html"),
                LinkExtractor.extract(Fixtures.html("blog/post1.html"), url("/blog/post1.html")));
    }

    @Test
    void handlesEmptyAndFragmentLinks() throws IOException {
        assertEquals(urls("/blog/post1.html", "/blog/post2.html", "/blog/post2.html", "/blog/post2.html"),
                LinkExtractor.extract(Fixtures.html("blog/post2.html"), url("/blog/post2.html")));
    }

    @Test
    void skipsNonWebLinks() throws IOException {
        assertEquals(urls("/index.html"),
                LinkExtractor.extract(Fixtures.html("contact.html"), url("/contact.html")));
    }
}
