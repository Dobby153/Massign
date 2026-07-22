package com.massign.scanner.scan;

import burp.api.montoya.http.message.HttpRequestResponse;
import burp.api.montoya.http.message.responses.HttpResponse;
import com.massign.scanner.diff.DiffResult;
import com.massign.scanner.vault.VaultEntry;

import java.util.List;

public record ScanResult(
        VaultEntry entry,
        String location,
        HttpResponse baselineResponse,
        HttpRequestResponse mutatedPair,
        List<HttpRequestResponse> intermediatePairs,
        HttpRequestResponse verifyPair,
        DiffResult diff
) {
    public static ScanResult singleRequest(VaultEntry entry, String location, HttpResponse baselineResponse,
                                            HttpRequestResponse mutatedPair, DiffResult diff) {
        return new ScanResult(entry, location, baselineResponse, mutatedPair, List.of(), null, diff);
    }

    public static ScanResult multipleStep(VaultEntry entry, String location, HttpResponse baselineResponse,
                                           HttpRequestResponse mutatedPair, List<HttpRequestResponse> intermediatePairs,
                                           HttpRequestResponse verifyPair, DiffResult diff) {
        return new ScanResult(entry, location, baselineResponse, mutatedPair, intermediatePairs, verifyPair, diff);
    }
}
