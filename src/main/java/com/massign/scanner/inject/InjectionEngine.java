package com.massign.scanner.inject;

import burp.api.montoya.http.message.ContentType;
import burp.api.montoya.http.message.requests.HttpRequest;
import com.massign.scanner.vault.VaultEntry;

import java.util.ArrayList;
import java.util.List;

public final class InjectionEngine {

    private InjectionEngine() {
    }

    public static List<Injected> injectAll(HttpRequest request, VaultEntry entry, InjectionOptions options) {
        List<Injected> results = new ArrayList<>();

        if (options.injectQueryString()) {
            results.add(new Injected("QUERY", UrlEncodedFormInjector.injectQueryString(request, entry, options)));
        }

        if (options.injectCookie()) {
            results.add(new Injected("COOKIE", CookieInjector.inject(request, entry, options)));
        }

        if (options.injectBody()) {
            results.addAll(injectBody(request, entry, options));
        }

        return results;
    }

    private static List<Injected> injectBody(HttpRequest request, VaultEntry entry, InjectionOptions options) {
        if (request.body() == null || request.body().length() == 0) {
            return List.of(new Injected("BODY", InjectionResult.skip("Request has no body; body injection skipped.")));
        }

        ContentType contentType = request.contentType();
        return switch (contentType) {
            case JSON -> JsonPathInjector.injectAll(request, entry, options);
            case URL_ENCODED -> List.of(new Injected("BODY", UrlEncodedFormInjector.inject(request, entry, options)));
            case MULTIPART -> List.of(new Injected("BODY", MultipartInjector.inject(request, entry, options)));
            case XML -> List.of(new Injected("BODY", XmlInjector.inject(request, entry, options)));
            default -> List.of(new Injected("BODY",
                    InjectionResult.skip("Unrecognized body content-type (" + contentType + "); body injection skipped.")));
        };
    }
}
