package com.massign.scanner.inject;

import burp.api.montoya.http.message.requests.HttpRequest;
import com.massign.scanner.vault.VaultEntry;

import java.util.ArrayList;
import java.util.List;

public final class JsonPathInjector {

    private JsonPathInjector() {
    }

    public static InjectionResult inject(HttpRequest request, VaultEntry entry, InjectionOptions options) {
        JsonBodyMutator.MutationResult result = entry.path().isPresent()
                ? JsonBodyMutator.tryInjectAtPath(request.bodyToString(), entry.parameterName(), entry.value(),
                        entry.path().get(), options.overrideExisting(), options.createMissingPath())
                : JsonBodyMutator.tryInjectTopLevel(request.bodyToString(), entry.parameterName(), entry.value(),
                        options.overrideExisting());

        if (result.skipped()) {
            return InjectionResult.skip(result.skipReason());
        }
        return InjectionResult.ok(request.withBody(result.mutatedBody()));
    }

    public static List<Injected> injectAll(HttpRequest request, VaultEntry entry, InjectionOptions options) {
        if (entry.path().isPresent() || !options.injectAtAllLevels()) {
            return List.of(new Injected("BODY", inject(request, entry, options)));
        }

        List<Injected> results = new ArrayList<>();
        List<JsonBodyMutator.LevelMutationResult> levelResults = JsonBodyMutator.injectAtAllLevels(
                request.bodyToString(), entry.parameterName(), entry.value(), options.overrideExisting());

        for (JsonBodyMutator.LevelMutationResult levelResult : levelResults) {
            String location = "BODY[" + levelResult.levelPath() + "]";
            InjectionResult injectionResult = levelResult.result().skipped()
                    ? InjectionResult.skip(levelResult.result().skipReason())
                    : InjectionResult.ok(request.withBody(levelResult.result().mutatedBody()));
            results.add(new Injected(location, injectionResult));
        }
        return results;
    }
}
