package com.massign.scanner.inject;

import burp.api.montoya.http.message.params.HttpParameter;
import burp.api.montoya.http.message.params.HttpParameterType;
import burp.api.montoya.http.message.requests.HttpRequest;
import com.massign.scanner.vault.VaultEntry;

public final class UrlEncodedFormInjector {

    private UrlEncodedFormInjector() {
    }

    public static InjectionResult inject(HttpRequest request, VaultEntry entry, InjectionOptions options) {
        boolean alreadyPresent = request.hasParameter(entry.parameterName(), HttpParameterType.BODY);
        if (alreadyPresent && !options.overrideExisting()) {
            return InjectionResult.skip("Body parameter \"" + entry.parameterName() + "\" already present and override is disabled.");
        }

        HttpParameter param = HttpParameter.bodyParameter(entry.parameterName(), entry.value());
        HttpRequest mutated = alreadyPresent
                ? request.withUpdatedParameters(param)
                : request.withAddedParameters(param);
        return InjectionResult.ok(mutated);
    }

    public static InjectionResult injectQueryString(HttpRequest request, VaultEntry entry, InjectionOptions options) {
        boolean alreadyPresent = request.hasParameter(entry.parameterName(), HttpParameterType.URL);
        if (alreadyPresent && !options.overrideExisting()) {
            return InjectionResult.skip("URL parameter \"" + entry.parameterName() + "\" already present and override is disabled.");
        }

        HttpParameter param = HttpParameter.urlParameter(entry.parameterName(), entry.value());
        HttpRequest mutated = alreadyPresent
                ? request.withUpdatedParameters(param)
                : request.withAddedParameters(param);
        return InjectionResult.ok(mutated);
    }
}
