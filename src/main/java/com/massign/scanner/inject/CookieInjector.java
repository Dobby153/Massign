package com.massign.scanner.inject;

import burp.api.montoya.http.message.params.HttpParameter;
import burp.api.montoya.http.message.params.HttpParameterType;
import burp.api.montoya.http.message.requests.HttpRequest;
import com.massign.scanner.vault.VaultEntry;

public final class CookieInjector {

    private CookieInjector() {
    }

    public static InjectionResult inject(HttpRequest request, VaultEntry entry, InjectionOptions options) {
        boolean alreadyPresent = request.hasParameter(entry.parameterName(), HttpParameterType.COOKIE);
        if (alreadyPresent && !options.overrideExisting()) {
            return InjectionResult.skip("Cookie \"" + entry.parameterName() + "\" already present and override is disabled.");
        }

        HttpParameter param = HttpParameter.cookieParameter(entry.parameterName(), entry.value());
        HttpRequest mutated = alreadyPresent
                ? request.withUpdatedParameters(param)
                : request.withAddedParameters(param);
        return InjectionResult.ok(mutated);
    }
}
