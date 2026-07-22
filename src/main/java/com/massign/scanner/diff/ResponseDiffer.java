package com.massign.scanner.diff;

import burp.api.montoya.http.message.HttpHeader;
import burp.api.montoya.http.message.responses.HttpResponse;

import java.util.List;
import java.util.Optional;

public final class ResponseDiffer {

    private ResponseDiffer() {
    }

    public static DiffResult diff(HttpResponse baseline, HttpResponse mutated, String parameterName,
                                   Optional<String> path, String injectedValue) {
        if (mutated == null) {
            return DiffResult.error("No response received for mutated request.");
        }
        String baselineBody = baseline != null ? baseline.bodyToString() : "";
        List<HeaderPair> baselineHeaders = baseline != null ? toHeaderPairs(baseline.headers()) : List.of();
        String mutatedBody = mutated.bodyToString();
        List<HeaderPair> mutatedHeaders = toHeaderPairs(mutated.headers());

        return diffBodies(baselineBody, baselineHeaders, mutatedBody, mutatedHeaders, parameterName, path, injectedValue);
    }

    public static DiffResult diffBodies(String baselineBody, List<HeaderPair> baselineHeaders,
                                         String mutatedBody, List<HeaderPair> mutatedHeaders,
                                         String parameterName, Optional<String> path,
                                         String injectedValue) {
        if (injectedValue == null || injectedValue.isEmpty()) {
            return DiffResult.skipped("Injected value was empty after resolution.");
        }

        Optional<StructuredMatcher.Match> structuredMatch = StructuredMatcher.findInJson(mutatedBody, parameterName, path, injectedValue)
                .or(() -> StructuredMatcher.findInXml(mutatedBody, parameterName, path, injectedValue));

        if (structuredMatch.isPresent()) {
            boolean alsoInBaseline = StructuredMatcher.findInJson(baselineBody, parameterName, path, injectedValue).isPresent()
                    || StructuredMatcher.findInXml(baselineBody, parameterName, path, injectedValue).isPresent();
            if (!alsoInBaseline) {
                StructuredMatcher.Match match = structuredMatch.get();
                return new DiffResult(Verdict.CONFIRMED, Optional.of(match.matchedPath()), Optional.of("BODY"), match.snippet(), true,
                        "Injected value found at structured path \"" + match.matchedPath()
                                + "\" in mutated response, absent from that same structured search in baseline.");
            }
        }

        return substringFallback(baselineBody, baselineHeaders, mutatedBody, mutatedHeaders, injectedValue);
    }

    private static DiffResult substringFallback(String baselineBody, List<HeaderPair> baselineHeaders,
                                                  String mutatedBody, List<HeaderPair> mutatedHeaders,
                                                  String injectedValue) {
        Optional<SubstringMatcher.Match> mutatedMatch = SubstringMatcher.find(mutatedBody, mutatedHeaders, injectedValue);
        if (mutatedMatch.isEmpty()) {
            return DiffResult.notReflected("Injected value not found in mutated response body/headers.");
        }

        boolean presentInBaseline = SubstringMatcher.contains(baselineBody, baselineHeaders, injectedValue);
        if (presentInBaseline) {
            return DiffResult.notReflected("Injected value already present in baseline response; not a signal.");
        }

        return new DiffResult(
                Verdict.POTENTIAL,
                Optional.empty(),
                Optional.of(mutatedMatch.get().location()),
                mutatedMatch.get().snippet(),
                false,
                "Injected value absent from baseline, present in " + mutatedMatch.get().location() + " of mutated response."
        );
    }

    private static List<HeaderPair> toHeaderPairs(List<HttpHeader> headers) {
        return headers.stream().map(h -> new HeaderPair(h.name(), h.value())).toList();
    }
}
