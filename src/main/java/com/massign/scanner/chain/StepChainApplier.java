package com.massign.scanner.chain;

import burp.api.montoya.http.message.requests.HttpRequest;
import burp.api.montoya.http.message.responses.HttpResponse;

import java.util.Map;
import java.util.Optional;

public final class StepChainApplier {

    private StepChainApplier() {
    }

    public static HttpRequest applySubstitutions(HttpRequest request, Map<String, String> capturedValues) {
        if (capturedValues == null || capturedValues.isEmpty()) {
            return request;
        }
        String raw = request.toString();
        String substituted = StepChainer.substitute(raw, capturedValues);
        if (substituted.equals(raw)) {
            return request;
        }
        HttpRequest rebuilt = HttpRequest.httpRequest(request.httpService(), substituted);
        return rebuilt.withBody(rebuilt.body());
    }

    public static Optional<String> extractFromResponse(String regex, HttpResponse response) {
        return response == null ? Optional.empty() : StepChainer.extract(regex, response.toString());
    }

    public static Optional<String> extractFromRequest(String regex, HttpRequest request) {
        return request == null ? Optional.empty() : StepChainer.extract(regex, request.toString());
    }
}
