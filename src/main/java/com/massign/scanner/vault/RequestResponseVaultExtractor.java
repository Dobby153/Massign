package com.massign.scanner.vault;

import burp.api.montoya.http.message.params.ParsedHttpParameter;
import burp.api.montoya.http.message.requests.HttpRequest;
import burp.api.montoya.http.message.responses.HttpResponse;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.List;

public final class RequestResponseVaultExtractor {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private RequestResponseVaultExtractor() {
    }

    public static List<VaultEntry> extract(HttpRequest request, HttpResponse response) {
        List<VaultEntry> entries = new ArrayList<>();

        if (request != null) {
            for (ParsedHttpParameter param : request.parameters()) {
                if (param.name() == null || param.name().isBlank()) {
                    continue;
                }
                entries.add(VaultEntry.of(param.name(), param.value(), VaultSource.FETCHED));
            }
        }

        if (response != null) {
            entries.addAll(extractJsonFields(response.bodyToString()));
        }

        return entries;
    }

    static List<VaultEntry> extractJsonFields(String json) {
        List<VaultEntry> entries = new ArrayList<>();
        JsonNode root;
        try {
            root = MAPPER.readTree(json);
        } catch (Exception e) {
            return entries;
        }
        if (root != null) {
            walk(root, entries);
        }
        return entries;
    }

    private static void walk(JsonNode node, List<VaultEntry> out) {
        if (node.isObject()) {
            node.fields().forEachRemaining(field -> {
                String key = field.getKey();
                JsonNode value = field.getValue();
                if (value.isValueNode() && !value.isNull() && !key.isBlank()) {
                    out.add(VaultEntry.of(key, value.asText(), VaultSource.FETCHED));
                }
                walk(value, out);
            });
        } else if (node.isArray()) {
            for (JsonNode child : node) {
                walk(child, out);
            }
        }
    }
}
