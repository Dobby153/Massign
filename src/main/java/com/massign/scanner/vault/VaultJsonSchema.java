package com.massign.scanner.vault;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.util.ArrayList;
import java.util.List;

public final class VaultJsonSchema {

    public record ImportResult(List<VaultEntry> entries, List<String> warnings) {
    }

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private VaultJsonSchema() {
    }

    public static String write(List<VaultEntry> entries) {
        ArrayNode array = MAPPER.createArrayNode();
        for (VaultEntry entry : entries) {
            ObjectNode node = array.addObject();
            node.put("parameter", entry.parameterName());
            node.put("value", entry.value());
            entry.path().ifPresent(path -> node.put("path", path));
        }
        try {
            return MAPPER.writerWithDefaultPrettyPrinter().writeValueAsString(array);
        } catch (Exception e) {
            throw new IllegalStateException("Failed to serialize vault to JSON", e);
        }
    }

    public static ImportResult parse(String json) {
        List<VaultEntry> entries = new ArrayList<>();
        List<String> warnings = new ArrayList<>();

        JsonNode root;
        try {
            root = MAPPER.readTree(json);
        } catch (Exception e) {
            warnings.add("Could not parse file as JSON: " + e.getMessage());
            return new ImportResult(entries, warnings);
        }

        if (!root.isArray()) {
            warnings.add("Top-level JSON must be an array of {parameter, value, path?} objects.");
            return new ImportResult(entries, warnings);
        }

        int index = 0;
        for (JsonNode node : root) {
            index++;
            if (!node.isObject()) {
                warnings.add("Entry " + index + ": skipped, not an object.");
                continue;
            }
            JsonNode paramNode = node.get("parameter");
            JsonNode valueNode = node.get("value");
            if (paramNode == null || paramNode.asText().isBlank()) {
                warnings.add("Entry " + index + ": skipped, missing/blank \"parameter\".");
                continue;
            }
            if (valueNode == null) {
                warnings.add("Entry " + index + ": skipped, missing \"value\".");
                continue;
            }
            String parameter = paramNode.asText();
            String value = valueNode.asText();
            JsonNode pathNode = node.get("path");
            String path = (pathNode != null && !pathNode.isNull()) ? pathNode.asText() : null;
            PathSyntax syntax = (path != null && !path.isBlank()) ? PathSyntax.JSON_DOTTED : PathSyntax.NONE;

            entries.add(VaultEntry.of(parameter, value, path, syntax, VaultSource.MANUAL_JSON));
        }

        return new ImportResult(entries, warnings);
    }
}
