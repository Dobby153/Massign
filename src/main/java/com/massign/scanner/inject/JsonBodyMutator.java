package com.massign.scanner.inject;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class JsonBodyMutator {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final Pattern SEGMENT_PATTERN = Pattern.compile("^([^\\[\\]]+)(?:\\[(\\d+)\\])?$");

    private JsonBodyMutator() {
    }

    public record MutationResult(boolean skipped, String skipReason, String mutatedBody) {
        static MutationResult ok(String body) {
            return new MutationResult(false, null, body);
        }

        static MutationResult skip(String reason) {
            return new MutationResult(true, reason, null);
        }
    }

    public record LevelMutationResult(String levelPath, MutationResult result) {
    }

    private record PathSegment(String key, Integer index) {
    }

    public static MutationResult tryInjectTopLevel(String bodyJson, String parameterName, String rawValue, boolean overrideExisting) {
        return tryInjectAtPath(bodyJson, parameterName, rawValue, null, overrideExisting, false);
    }

    public static MutationResult tryInjectAtPath(String bodyJson, String parameterName, String rawValue,
                                                  String path, boolean overrideExisting, boolean createMissingPath) {
        Optional<JsonNode> parsed = parseObject(bodyJson);
        if (parsed.isEmpty()) {
            return MutationResult.skip("Invalid JSON body, or body root is not an object.");
        }
        JsonNode root = parsed.get().deepCopy();

        List<PathSegment> segments;
        String targetKey;
        try {
            segments = (path == null || path.isBlank()) ? List.of() : parsePath(path);
        } catch (IllegalArgumentException e) {
            return MutationResult.skip("Invalid path: " + e.getMessage());
        }
        targetKey = segments.isEmpty() ? parameterName : segments.get(segments.size() - 1).key();

        JsonNode parent = root;
        for (int i = 0; i < segments.size() - 1; i++) {
            parent = navigateOrCreate(parent, segments.get(i), createMissingPath);
            if (parent == null) {
                return MutationResult.skip("Path segment \"" + segments.get(i).key()
                        + "\" not found and createMissingPath is disabled.");
            }
        }

        if (!parent.isObject()) {
            return MutationResult.skip("Path does not resolve to a JSON object; cannot inject.");
        }
        ObjectNode parentObject = (ObjectNode) parent;

        Integer lastIndex = segments.isEmpty() ? null : segments.get(segments.size() - 1).index();
        if (lastIndex != null) {
            return injectIntoArrayElement(parentObject, targetKey, lastIndex, rawValue, overrideExisting, createMissingPath, root);
        }

        boolean alreadyPresent = parentObject.has(targetKey);
        if (alreadyPresent && !overrideExisting) {
            return MutationResult.skip("Parameter \"" + targetKey + "\" already present and override is disabled.");
        }
        parentObject.set(targetKey, coerceValue(rawValue));

        return serialize(root);
    }

    public static List<LevelMutationResult> injectAtAllLevels(String bodyJson, String parameterName, String rawValue, boolean overrideExisting) {
        List<LevelMutationResult> results = new ArrayList<>();
        Optional<JsonNode> parsed = parseObject(bodyJson);
        if (parsed.isEmpty()) {
            results.add(new LevelMutationResult("", MutationResult.skip("Invalid JSON body, or body root is not an object.")));
            return results;
        }

        List<String> levelPaths = new ArrayList<>();
        collectObjectPaths(parsed.get(), "", levelPaths);

        for (String levelPath : levelPaths) {
            MutationResult result = levelPath.isEmpty()
                    ? tryInjectTopLevel(bodyJson, parameterName, rawValue, overrideExisting)
                    : tryInjectAtPath(bodyJson, parameterName, rawValue, levelPath + "." + parameterName, overrideExisting, false);
            results.add(new LevelMutationResult(levelPath.isEmpty() ? "(root)" : levelPath, result));
        }
        return results;
    }

    private static void collectObjectPaths(JsonNode node, String currentPath, List<String> out) {
        if (!node.isObject()) {
            return;
        }
        out.add(currentPath);
        node.fields().forEachRemaining(entry -> {
            String childPath = currentPath.isEmpty() ? entry.getKey() : currentPath + "." + entry.getKey();
            collectObjectPaths(entry.getValue(), childPath, out);
        });
    }

    private static JsonNode navigateOrCreate(JsonNode current, PathSegment segment, boolean createMissingPath) {
        if (!current.isObject()) {
            return null;
        }
        ObjectNode currentObject = (ObjectNode) current;
        JsonNode child = currentObject.get(segment.key());

        if (child == null) {
            if (!createMissingPath) {
                return null;
            }
            child = segment.index() != null ? MAPPER.createArrayNode() : MAPPER.createObjectNode();
            currentObject.set(segment.key(), child);
        }

        if (segment.index() != null) {
            if (!child.isArray()) {
                return null;
            }
            ArrayNode arrayChild = (ArrayNode) child;
            while (arrayChild.size() <= segment.index()) {
                if (!createMissingPath) {
                    return null;
                }
                arrayChild.addObject();
            }
            return arrayChild.get(segment.index());
        }

        return child;
    }

    private static MutationResult injectIntoArrayElement(ObjectNode parentObject, String arrayKey, int index, String rawValue,
                                                           boolean overrideExisting, boolean createMissingPath, JsonNode root) {
        JsonNode arrayNode = parentObject.get(arrayKey);
        if (arrayNode == null || !arrayNode.isArray()) {
            if (!createMissingPath) {
                return MutationResult.skip("Array \"" + arrayKey + "\" not found and createMissingPath is disabled.");
            }
            arrayNode = MAPPER.createArrayNode();
            parentObject.set(arrayKey, arrayNode);
        }
        ArrayNode array = (ArrayNode) arrayNode;
        while (array.size() <= index) {
            if (!createMissingPath) {
                return MutationResult.skip("Array index " + index + " out of bounds and createMissingPath is disabled.");
            }
            array.addNull();
        }

        boolean alreadyPresent = !array.get(index).isNull();
        if (alreadyPresent && !overrideExisting) {
            return MutationResult.skip("Array element at index " + index + " already present and override is disabled.");
        }
        array.set(index, coerceValue(rawValue));

        return serialize(root);
    }

    private static MutationResult serialize(JsonNode root) {
        try {
            return MutationResult.ok(MAPPER.writeValueAsString(root));
        } catch (Exception e) {
            return MutationResult.skip("Failed to serialize mutated JSON body: " + e.getMessage());
        }
    }

    private static List<PathSegment> parsePath(String path) {
        List<PathSegment> result = new ArrayList<>();
        for (String token : path.split("\\.")) {
            if (token.isBlank()) {
                continue;
            }
            Matcher m = SEGMENT_PATTERN.matcher(token);
            if (!m.matches()) {
                throw new IllegalArgumentException("invalid segment \"" + token + "\"");
            }
            String key = m.group(1);
            Integer index = m.group(2) != null ? Integer.parseInt(m.group(2)) : null;
            result.add(new PathSegment(key, index));
        }
        if (result.isEmpty()) {
            throw new IllegalArgumentException("path was blank");
        }
        return result;
    }

    private static JsonNode coerceValue(String rawValue) {
        try {
            return MAPPER.readTree(rawValue);
        } catch (Exception e) {
            return MAPPER.getNodeFactory().textNode(rawValue);
        }
    }

    static Optional<JsonNode> parseObject(String bodyJson) {
        try {
            JsonNode root = MAPPER.readTree(bodyJson);
            return root.isObject() ? Optional.of(root) : Optional.empty();
        } catch (Exception e) {
            return Optional.empty();
        }
    }
}
