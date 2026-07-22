package com.massign.scanner.inject;

import burp.api.montoya.http.message.requests.HttpRequest;

public record InjectionResult(boolean skipped, String skipReason, HttpRequest request) {
    public static InjectionResult ok(HttpRequest request) {
        return new InjectionResult(false, null, request);
    }

    public static InjectionResult skip(String reason) {
        return new InjectionResult(true, reason, null);
    }
}
