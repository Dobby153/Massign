package com.massign.scanner.chain;

import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class StepChainerTest {

    @Test
    void extractsFirstCaptureGroup() {
        String response = "HTTP/1.1 200 OK\r\n\r\n{\"token\":\"abc123\"}";
        Optional<String> value = StepChainer.extract("\"token\":\"([a-z0-9]+)\"", response);
        assertEquals(Optional.of("abc123"), value);
    }

    @Test
    void extractsWholeMatchWhenRegexHasNoGroup() {
        Optional<String> value = StepChainer.extract("abc[0-9]+", "prefix abc789 suffix");
        assertEquals(Optional.of("abc789"), value);
    }

    @Test
    void extractReturnsEmptyWhenNoMatch() {
        assertEquals(Optional.empty(), StepChainer.extract("notpresent", "the quick brown fox"));
    }

    @Test
    void extractReturnsEmptyForBlankOrNullRegex() {
        assertEquals(Optional.empty(), StepChainer.extract("", "anything"));
        assertEquals(Optional.empty(), StepChainer.extract(null, "anything"));
    }

    @Test
    void extractReturnsEmptyForInvalidRegexInsteadOfThrowing() {
        assertEquals(Optional.empty(), StepChainer.extract("(unclosed", "anything"));
    }

    @Test
    void substitutesPlaceholderWithCapturedValue() {
        String request = "GET /profile HTTP/1.1\r\nCookie: session={{sessionToken}}\r\n\r\n";
        String result = StepChainer.substitute(request, Map.of("sessionToken", "abc123"));
        assertEquals("GET /profile HTTP/1.1\r\nCookie: session=abc123\r\n\r\n", result);
    }

    @Test
    void leavesUnmatchedPlaceholdersAsIs() {
        String request = "Cookie: session={{sessionToken}}; other={{csrfToken}}";
        String result = StepChainer.substitute(request, Map.of("sessionToken", "abc123"));
        assertEquals("Cookie: session=abc123; other={{csrfToken}}", result);
    }

    @Test
    void substituteIsNoOpWithNoCapturedValues() {
        String request = "Cookie: session={{sessionToken}}";
        assertEquals(request, StepChainer.substitute(request, Map.of()));
    }

    @Test
    void referencedPlaceholdersFindsAllNamesInOrder() {
        String request = "Cookie: session={{sessionToken}}; csrf={{csrfToken}}; again={{sessionToken}}";
        assertEquals(java.util.List.of("sessionToken", "csrfToken"), java.util.List.copyOf(StepChainer.referencedPlaceholders(request)));
    }

    @Test
    void referencedPlaceholdersEmptyWhenNoneFound() {
        assertTrue(StepChainer.referencedPlaceholders("no placeholders here").isEmpty());
    }
}
