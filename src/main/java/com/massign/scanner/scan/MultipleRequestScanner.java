package com.massign.scanner.scan;

import burp.api.montoya.MontoyaApi;
import burp.api.montoya.http.message.HttpRequestResponse;
import burp.api.montoya.http.message.requests.HttpRequest;
import burp.api.montoya.http.message.responses.HttpResponse;
import com.massign.scanner.burp.HttpSender;
import com.massign.scanner.chain.ExtractionRule;
import com.massign.scanner.chain.StepChainApplier;
import com.massign.scanner.diff.DiffResult;
import com.massign.scanner.diff.ResponseDiffer;
import com.massign.scanner.hackvertor.ValueResolver;
import com.massign.scanner.inject.InjectionEngine;
import com.massign.scanner.inject.InjectionOptions;
import com.massign.scanner.inject.Injected;
import com.massign.scanner.vault.VaultEntry;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class MultipleRequestScanner {

    private MultipleRequestScanner() {
    }

    public static void run(MontoyaApi api, List<HttpRequest> steps, List<List<ExtractionRule>> extractionRulesPerStep,
                            HttpResponse baselineLastResponse, List<VaultEntry> vaultEntries, InjectionOptions options,
                            long delayMillis, ValueResolver resolver, ScanEngine engine, ScanProgressListener listener) {
        List<VaultEntry> enabled = vaultEntries.stream().filter(VaultEntry::enabled).toList();
        listener.onStarted(enabled.size());

        int completed = 0;
        for (VaultEntry entry : enabled) {
            if (engine.isCancelled()) {
                listener.onCancelled();
                return;
            }

            VaultEntry resolvedEntry = entry.withValue(resolver.resolve(entry.value()));
            List<Injected> injections = InjectionEngine.injectAll(steps.get(0), resolvedEntry, options);

            for (Injected injected : injections) {
                if (injected.result().skipped()) {
                    listener.onResult(ScanResult.multipleStep(entry, injected.location(), baselineLastResponse,
                            null, List.of(), null, DiffResult.skipped(injected.result().skipReason())));
                    continue;
                }

                Map<String, String> captured = new LinkedHashMap<>();

                HttpRequestResponse mutatedFirstPair;
                try {
                    mutatedFirstPair = HttpSender.send(api, injected.result().request());
                } catch (Exception e) {
                    listener.onResult(ScanResult.multipleStep(entry, injected.location(), baselineLastResponse,
                            null, List.of(), null, DiffResult.error("Failed to send mutated step 1 request: " + e.getMessage())));
                    continue;
                }
                captureAll(captured, extractionRulesPerStep, 0, mutatedFirstPair);

                List<HttpRequestResponse> intermediatePairs = new ArrayList<>();
                boolean relayFailed = false;
                for (int i = 1; i < steps.size() - 1; i++) {
                    HttpRequest stepRequest = StepChainApplier.applySubstitutions(steps.get(i), captured);
                    try {
                        HttpRequestResponse pair = HttpSender.send(api, stepRequest);
                        intermediatePairs.add(pair);
                        captureAll(captured, extractionRulesPerStep, i, pair);
                    } catch (Exception e) {
                        listener.onResult(ScanResult.multipleStep(entry, injected.location(), baselineLastResponse,
                                mutatedFirstPair, intermediatePairs, null,
                                DiffResult.error("Failed to send step " + (i + 1) + " request: " + e.getMessage())));
                        relayFailed = true;
                        break;
                    }
                }
                if (relayFailed) {
                    continue;
                }

                HttpRequest verifyRequest = StepChainApplier.applySubstitutions(steps.get(steps.size() - 1), captured);
                HttpRequestResponse verifyPair;
                try {
                    verifyPair = HttpSender.send(api, verifyRequest);
                } catch (Exception e) {
                    listener.onResult(ScanResult.multipleStep(entry, injected.location(), baselineLastResponse,
                            mutatedFirstPair, intermediatePairs, null,
                            DiffResult.error("Failed to send verify step " + steps.size() + " request: " + e.getMessage())));
                    continue;
                }

                DiffResult diff = ResponseDiffer.diff(baselineLastResponse, verifyPair.response(),
                        resolvedEntry.parameterName(), resolvedEntry.path(), resolvedEntry.value());
                listener.onResult(ScanResult.multipleStep(entry, injected.location(), baselineLastResponse,
                        mutatedFirstPair, intermediatePairs, verifyPair, diff));
            }

            completed++;
            listener.onEntryCompleted(completed, enabled.size());
            engine.sleepDelay(delayMillis);
        }

        listener.onFinished();
    }

    private static void captureAll(Map<String, String> captured, List<List<ExtractionRule>> extractionRulesPerStep,
                                    int stepIndex, HttpRequestResponse pair) {
        if (stepIndex >= extractionRulesPerStep.size()) {
            return;
        }
        for (ExtractionRule rule : extractionRulesPerStep.get(stepIndex)) {
            if (!rule.isActive()) {
                continue;
            }
            Optional<String> value = rule.source() == ExtractionRule.Source.REQUEST
                    ? StepChainApplier.extractFromRequest(rule.regex(), pair.request())
                    : StepChainApplier.extractFromResponse(rule.regex(), pair.response());
            value.ifPresent(v -> captured.put(rule.parameterName(), v));
        }
    }
}
