package io.github.andenbeers;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class RobotsRulesTest {

    @Test
    void disallowBlocksThePrefix() {
        RobotsRules rules = new RobotsRules("User-agent: *\nDisallow: /private/");
        assertFalse(rules.allows("/private/"));
        assertFalse(rules.allows("/private/deep/secret.html"));
        assertTrue(rules.allows("/products/"));
        assertTrue(rules.allows("/privateer.html"));
    }

    @Test
    void prefixWithoutSlashBlocksMore() {
        assertFalse(new RobotsRules("User-agent: *\nDisallow: /private").allows("/privateer.html"));
    }

    @Test
    void missingOrEmptyRulesAllowEverything() {
        assertTrue(new RobotsRules("").allows("/a"));
        assertTrue(new RobotsRules(null).allows("/a"));
        assertTrue(new RobotsRules("User-agent: *\nDisallow:").allows("/a"));
    }

    @Test
    void disallowRootBlocksEverything() {
        RobotsRules rules = new RobotsRules("User-agent: *\nDisallow: /");
        assertFalse(rules.allows("/a"));
        assertFalse(rules.allows(""));
        assertFalse(rules.allows(null));
    }

    @Test
    void onlyTheStarGroupApplies() {
        RobotsRules rules = new RobotsRules(
                "User-agent: OtherBot\nDisallow: /a\n\nUser-agent: *\nDisallow: /b\n\nUser-agent: Third\nDisallow: /c");
        assertTrue(rules.allows("/a"));
        assertFalse(rules.allows("/b"));
        assertTrue(rules.allows("/c"));
    }

    @Test
    void groupedAgentLinesShareRules() {
        assertFalse(new RobotsRules("User-agent: *\nUser-agent: OtherBot\nDisallow: /a").allows("/a"));
        assertFalse(new RobotsRules("User-agent: OtherBot\nUser-agent: *\nDisallow: /a").allows("/a"));
    }

    @Test
    void handlesCommentsCaseWindowsEndingsAndByteOrderMark() {
        RobotsRules rules = new RobotsRules(
                "﻿# top\r\nUSER-AGENT: *\r\n\r\nDISALLOW: /a # trailing\r\ndisallow: /b\r\n");
        assertFalse(rules.allows("/a"));
        assertFalse(rules.allows("/b"));
        assertTrue(rules.allows("/c"));
    }

    @Test
    void ignoresUnsupportedAndBrokenLines() {
        RobotsRules rules = new RobotsRules(
                "garbage\nUser-agent: *\nAllow: /a\nCrawl-delay: 5\nSitemap: http://x/s.xml\nDisallow: /a");
        assertFalse(rules.allows("/a"));
        assertTrue(rules.allows("/b"));
    }

    @Test
    void ignoresDisallowBeforeAnyAgent() {
        assertTrue(new RobotsRules("Disallow: /a\nUser-agent: *").allows("/a"));
    }
}
