package io.github.andenbeers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class FetchResultTest {

    @Test
    void ofIsNotRedirected() {
        FetchResult result = FetchResult.of("http://a/", 200, "x");
        assertEquals("http://a/", result.finalUrl());
        assertFalse(result.isRedirected());
    }

    @Test
    void differentFinalUrlIsRedirected() {
        assertTrue(new FetchResult("http://a/", "http://a/b", 200, "").isRedirected());
    }

    @ParameterizedTest
    @CsvSource({"199, false", "200, true", "299, true", "300, false", "404, false", "500, false"})
    void successRange(int status, boolean expected) {
        assertEquals(expected, FetchResult.of("http://a/", status, "").isSuccess());
    }

    @Test
    void rejectsBadValues() {
        assertThrows(NullPointerException.class, () -> new FetchResult(null, "u", 200, ""));
        assertThrows(NullPointerException.class, () -> new FetchResult("u", null, 200, ""));
        assertThrows(IllegalArgumentException.class, () -> FetchResult.of("u", 99, ""));
        assertThrows(IllegalArgumentException.class, () -> FetchResult.of("u", 600, ""));
    }

    @Test
    void nullBodyBecomesEmpty() {
        assertEquals("", FetchResult.of("u", 200, null).body());
    }
}
