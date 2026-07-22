package com.massign.scanner.scan;

import burp.api.montoya.MontoyaApi;
import burp.api.montoya.http.message.HttpRequestResponse;
import burp.api.montoya.http.message.requests.HttpRequest;
import burp.api.montoya.http.message.responses.HttpResponse;
import com.massign.scanner.burp.HttpSender;
import com.massign.scanner.diff.DiffResult;
import com.massign.scanner.diff.ResponseDiffer;
import com.massign.scanner.hackvertor.ValueResolver;
import com.massign.scanner.inject.InjectionEngine;
import com.massign.scanner.inject.InjectionOptions;
import com.massign.scanner.inject.Injected;
import com.massign.scanner.vault.VaultEntry;

import java.util.List;

public final class SingleRequestScanner {

    private SingleRequestScanner() {
    }

    public static void run(MontoyaApi api, HttpRequest baseRequest, HttpResponse baselineResponse,
                            List<VaultEntry> vaultEntries, InjectionOptions options, long delayMillis,
                            ValueResolver resolver, ScanEngine engine, ScanProgressListener listener) {
        List<VaultEntry> enabled = vaultEntries.stream().filter(VaultEntry::enabled).toList();
        listener.onStarted(enabled.size());

        int completed = 0;
        for (VaultEntry entry : enabled) {
            if (engine.isCancelled()) {
                listener.onCancelled();
                return;
            }

            VaultEntry resolvedEntry = entry.withValue(resolver.resolve(entry.value()));
            List<Injected> injections = InjectionEngine.injectAll(baseRequest, resolvedEntry, options);

            for (Injected injected : injections) {
                if (injected.result().skipped()) {
                    ScanResult result = ScanResult.singleRequest(entry, injected.location(), baselineResponse, null,
                            DiffResult.skipped(injected.result().skipReason()));
                    listener.onResult(result);
                    continue;
                }

                HttpRequestResponse mutatedPair;
                try {
                    mutatedPair = HttpSender.send(api, injected.result().request());
                } catch (Exception e) {
                    ScanResult result = ScanResult.singleRequest(entry, injected.location(), baselineResponse, null,
                            DiffResult.error("Failed to send mutated request: " + e.getMessage()));
                    listener.onResult(result);
                    continue;
                }

                DiffResult diff = ResponseDiffer.diff(baselineResponse, mutatedPair.response(),
                        resolvedEntry.parameterName(), resolvedEntry.path(), resolvedEntry.value());
                listener.onResult(ScanResult.singleRequest(entry, injected.location(), baselineResponse, mutatedPair, diff));
            }

            completed++;
            listener.onEntryCompleted(completed, enabled.size());
            engine.sleepDelay(delayMillis);
        }

        listener.onFinished();
    }
}
