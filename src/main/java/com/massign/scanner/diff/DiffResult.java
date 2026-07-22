package com.massign.scanner.diff;

import java.util.Optional;

public record DiffResult(
        Verdict verdict,
        Optional<String> matchedPath,
        Optional<String> matchedLocation,
        String snippet,
        boolean structuredMatch,
        String note
) {
    public static DiffResult notReflected(String note) {
        return new DiffResult(Verdict.NOT_REFLECTED, Optional.empty(), Optional.empty(), "", false, note);
    }

    public static DiffResult skipped(String note) {
        return new DiffResult(Verdict.SKIPPED, Optional.empty(), Optional.empty(), "", false, note);
    }

    public static DiffResult error(String note) {
        return new DiffResult(Verdict.ERROR, Optional.empty(), Optional.empty(), "", false, note);
    }
}
