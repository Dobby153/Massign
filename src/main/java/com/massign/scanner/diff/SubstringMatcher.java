package com.massign.scanner.diff;

import java.util.List;
import java.util.Optional;

public final class SubstringMatcher {

    public record Match(String location, String snippet) {
    }

    private static final int SNIPPET_RADIUS = 100;

    private SubstringMatcher() {
    }

    public static Optional<Match> find(String body, List<HeaderPair> headers, String needle) {
        if (needle == null || needle.isEmpty()) {
            return Optional.empty();
        }

        if (body != null) {
            int idx = body.indexOf(needle);
            if (idx >= 0) {
                return Optional.of(new Match("BODY", snippet(body, idx, needle.length())));
            }
        }

        if (headers != null) {
            for (HeaderPair header : headers) {
                String value = header.value();
                if (value != null && value.contains(needle)) {
                    return Optional.of(new Match("HEADER:" + header.name(), value));
                }
            }
        }

        return Optional.empty();
    }

    public static boolean contains(String body, List<HeaderPair> headers, String needle) {
        return find(body, headers, needle).isPresent();
    }

    private static String snippet(String body, int index, int matchLength) {
        int start = Math.max(0, index - SNIPPET_RADIUS);
        int end = Math.min(body.length(), index + matchLength + SNIPPET_RADIUS);
        return body.substring(start, end);
    }
}
