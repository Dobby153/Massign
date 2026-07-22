package com.massign.scanner.inject;

import burp.api.montoya.http.message.requests.HttpRequest;
import com.massign.scanner.vault.VaultEntry;

public final class XmlInjector {

    private XmlInjector() {
    }

    public static InjectionResult inject(HttpRequest request, VaultEntry entry, InjectionOptions options) {
        XmlBodyMutator.MutationResult result = XmlBodyMutator.tryInject(
                request.bodyToString(), entry.parameterName(), entry.value(),
                entry.path().orElse(null), options.overrideExisting(), options.createMissingPath());

        if (result.skipped()) {
            return InjectionResult.skip(result.skipReason());
        }
        return InjectionResult.ok(request.withBody(result.mutatedBody()));
    }
}
