package com.massign.scanner.vault;

import burp.api.montoya.MontoyaApi;
import burp.api.montoya.http.message.ContentType;
import burp.api.montoya.http.message.params.ParsedHttpParameter;
import burp.api.montoya.http.message.requests.HttpRequest;
import burp.api.montoya.proxy.ProxyHttpRequestResponse;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

public final class ProxyHistoryVaultImporter {

    public record Filters(Set<String> methods, Set<ContentType> contentTypes) {
        public static Filters any() {
            return new Filters(Set.of(), Set.of());
        }
    }

    private ProxyHistoryVaultImporter() {
    }

    public static List<VaultEntry> harvest(MontoyaApi api, Filters filters) {
        List<VaultEntry> entries = new ArrayList<>();

        for (ProxyHttpRequestResponse item : api.proxy().history()) {
            HttpRequest request = item.request();

            if (!api.scope().isInScope(request.url())) {
                continue;
            }
            if (!filters.methods().isEmpty() && !filters.methods().contains(request.method())) {
                continue;
            }
            if (!filters.contentTypes().isEmpty() && !filters.contentTypes().contains(request.contentType())) {
                continue;
            }

            for (ParsedHttpParameter param : request.parameters()) {
                if (param.name() == null || param.name().isBlank()) {
                    continue;
                }
                entries.add(VaultEntry.of(param.name(), param.value(), VaultSource.PROXY_HISTORY));
            }
        }

        return entries;
    }
}
