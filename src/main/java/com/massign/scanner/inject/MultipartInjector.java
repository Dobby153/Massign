package com.massign.scanner.inject;

import burp.api.montoya.http.message.params.HttpParameter;
import burp.api.montoya.http.message.params.HttpParameterType;
import burp.api.montoya.http.message.requests.HttpRequest;
import com.massign.scanner.vault.VaultEntry;

public final class MultipartInjector {

    private MultipartInjector() {
    }

    public static InjectionResult inject(HttpRequest request, VaultEntry entry, InjectionOptions options) {
        boolean alreadyPresent = request.hasParameter(entry.parameterName(), HttpParameterType.MULTIPART_ATTRIBUTE);
        if (alreadyPresent && !options.overrideExisting()) {
            return InjectionResult.skip("Multipart field \"" + entry.parameterName() + "\" already present and override is disabled.");
        }

        HttpParameter param = HttpParameter.parameter(entry.parameterName(), entry.value(), HttpParameterType.MULTIPART_ATTRIBUTE);
        HttpRequest mutated = alreadyPresent
                ? request.withUpdatedParameters(param)
                : request.withAddedParameters(param);
        return InjectionResult.ok(mutated);
    }
}
