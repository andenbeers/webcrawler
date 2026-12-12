package io.github.andenbeers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import org.junit.jupiter.api.Test;

class PageParserTest {

    @Test
    void readsFixtureTitles() throws IOException {
        assertEquals("Fixture Home", PageParser.title(Fixtures.html("index.html")));
        assertEquals("Product List", PageParser.title(Fixtures.html("products/list.html")));
        assertEquals("First Post", PageParser.title(Fixtures.html("blog/post1.html")));
        assertEquals("", PageParser.title(Fixtures.html("blog/post2.html")));
    }

    @Test
    void titleHandlesCaseAttributesEntitiesAndSpacing() {
        assertEquals("Up", PageParser.title("<TITLE>Up</TITLE>"));
        assertEquals("A", PageParser.title("<title lang=\"en\">A</title>"));
        assertEquals("Tom & Jerry <3", PageParser.title("<title>\n  Tom &amp;\n  Jerry &lt;3 </title>"));
        assertEquals("\"q\" >", PageParser.title("<title>&quot;q&quot; &gt;</title>"));
        assertEquals("", PageParser.title(null));
    }

    @Test
    void summaryIsShortPlainText() throws IOException {
        String summary = PageParser.summary(Fixtures.html("index.html"));
        assertTrue(summary.length() <= PageParser.SUMMARY_LENGTH);
        assertTrue(summary.startsWith("Welcome to the Fixture Site"));
        assertFalse(summary.contains("<"));
        assertFalse(summary.contains(">"));
    }

    @Test
    void summaryLeavesOutHiddenContent() {
        assertEquals("shown text", PageParser.summary(
                "<title>T</title><!-- c --><script>var x = 1;</script><style>p{}</style><p>shown</p> <p>text</p>"));
    }

    @Test
    void unclosedHiddenBlocksAreDropped() {
        assertEquals("a", PageParser.summary("a <script>var secret = 1;"));
        assertEquals("a", PageParser.summary("a <style>p {}"));
        assertEquals("a", PageParser.summary("a <!-- never closed"));
    }

    @Test
    void strayAngleBracketIsKept() {
        assertEquals("1 < 2 and more", PageParser.summary("<p>1 < 2 and <b>more</b></p>"));
    }

    @Test
    void emptyShortAndNullPages() {
        assertEquals("", PageParser.summary(""));
        assertEquals("", PageParser.summary(null));
        assertEquals("short", PageParser.summary("<p>short</p>"));
    }

    @Test
    void doesNotSplitASurrogatePair() {
        String text = "a".repeat(PageParser.SUMMARY_LENGTH - 1) + "😀";
        assertEquals("a".repeat(PageParser.SUMMARY_LENGTH - 1), PageParser.summary(text));
    }
}
