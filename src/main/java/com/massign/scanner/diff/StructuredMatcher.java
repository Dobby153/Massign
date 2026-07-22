package com.massign.scanner.diff;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.AbstractMap;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

public final class StructuredMatcher {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    public record Match(String matchedPath, String snippet) {
    }

    private StructuredMatcher() {
    }

    public static Optional<Match> findInJson(String body, String parameterName, Optional<String> explicitPath, String targetValue) {
        JsonNode root;
        try {
            root = MAPPER.readTree(body);
        } catch (Exception e) {
            return Optional.empty();
        }
        if (root == null || root.isMissingNode() || root.isNull()) {
            return Optional.empty();
        }

        if (explicitPath.isPresent()) {
            Optional<Match> exact = findAtJsonPath(root, explicitPath.get(), targetValue);
            if (exact.isPresent()) {
                return exact;
            }
        }

        Set<String> candidateNames = casingVariants(parameterName);
        Deque<Map.Entry<String, JsonNode>> queue = new ArrayDeque<>();
        queue.add(new AbstractMap.SimpleEntry<>("", root));
        while (!queue.isEmpty()) {
            Map.Entry<String, JsonNode> current = queue.poll();
            JsonNode node = current.getValue();
            String nodePath = current.getKey();

            if (node.isObject()) {
                Iterator<Map.Entry<String, JsonNode>> fields = node.fields();
                while (fields.hasNext()) {
                    Map.Entry<String, JsonNode> field = fields.next();
                    String childPath = nodePath.isEmpty() ? field.getKey() : nodePath + "." + field.getKey();
                    if (candidateNames.contains(field.getKey()) && valueMatches(field.getValue(), targetValue)) {
                        return Optional.of(new Match(childPath, field.getValue().toString()));
                    }
                    queue.add(new AbstractMap.SimpleEntry<>(childPath, field.getValue()));
                }
            } else if (node.isArray()) {
                for (int i = 0; i < node.size(); i++) {
                    queue.add(new AbstractMap.SimpleEntry<>(nodePath + "[" + i + "]", node.get(i)));
                }
            }
        }
        return Optional.empty();
    }

    private static Optional<Match> findAtJsonPath(JsonNode root, String path, String targetValue) {
        JsonNode current = root;
        for (String token : path.split("\\.")) {
            if (token.isBlank() || current == null) {
                continue;
            }
            String key = token;
            Integer index = null;
            int bracket = token.indexOf('[');
            if (bracket >= 0 && token.endsWith("]")) {
                key = token.substring(0, bracket);
                try {
                    index = Integer.parseInt(token.substring(bracket + 1, token.length() - 1));
                } catch (NumberFormatException ignored) {
                    return Optional.empty();
                }
            }
            current = key.isEmpty() ? current : current.get(key);
            if (index != null && current != null) {
                current = current.get(index);
            }
        }
        if (current != null && valueMatches(current, targetValue)) {
            return Optional.of(new Match(path, current.toString()));
        }
        return Optional.empty();
    }

    private static boolean valueMatches(JsonNode node, String targetValue) {
        if (node == null || node.isNull() || targetValue == null) {
            return false;
        }
        return targetValue.equals(node.asText()) || targetValue.equals(node.toString());
    }

    public static Optional<Match> findInXml(String body, String parameterName, Optional<String> explicitPath, String targetValue) {
        Document document;
        try {
            document = parseHardened(body);
        } catch (Exception e) {
            return Optional.empty();
        }
        Element root = document.getDocumentElement();
        if (root == null) {
            return Optional.empty();
        }

        Set<String> candidateNames = casingVariants(parameterName);
        Deque<Map.Entry<String, Element>> queue = new ArrayDeque<>();
        queue.add(new AbstractMap.SimpleEntry<>("", root));
        while (!queue.isEmpty()) {
            Map.Entry<String, Element> current = queue.poll();
            Element element = current.getValue();
            String elementPath = current.getKey().isEmpty() ? element.getTagName() : current.getKey() + "." + element.getTagName();

            for (String candidate : candidateNames) {
                if (element.hasAttribute(candidate) && element.getAttribute(candidate).equals(targetValue)) {
                    return Optional.of(new Match(elementPath + "@" + candidate, element.getAttribute(candidate)));
                }
            }
            if (candidateNames.contains(element.getTagName()) && targetValue.equals(directText(element))) {
                return Optional.of(new Match(elementPath, directText(element)));
            }

            NodeList children = element.getChildNodes();
            for (int i = 0; i < children.getLength(); i++) {
                if (children.item(i) instanceof Element childElement) {
                    queue.add(new AbstractMap.SimpleEntry<>(current.getKey(), childElement));
                }
            }
        }
        return Optional.empty();
    }

    private static String directText(Element element) {
        StringBuilder sb = new StringBuilder();
        NodeList children = element.getChildNodes();
        for (int i = 0; i < children.getLength(); i++) {
            Node child = children.item(i);
            if (child.getNodeType() == Node.TEXT_NODE) {
                sb.append(child.getNodeValue());
            }
        }
        return sb.toString().trim();
    }

    private static Document parseHardened(String xmlBody) throws Exception {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
        factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
        factory.setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false);
        factory.setXIncludeAware(false);
        factory.setExpandEntityReferences(false);
        factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
        factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");

        DocumentBuilder builder = factory.newDocumentBuilder();
        return builder.parse(new ByteArrayInputStream(xmlBody.getBytes(StandardCharsets.UTF_8)));
    }

    private static Set<String> casingVariants(String name) {
        Set<String> variants = new HashSet<>();
        variants.add(name);
        String snake = toSnakeCase(name);
        String camel = toCamelCase(name);
        variants.add(snake);
        variants.add(camel);
        variants.add(capitalize(camel));
        return variants;
    }

    private static String toCamelCase(String snakeOrCamel) {
        if (!snakeOrCamel.contains("_")) {
            return snakeOrCamel;
        }
        String[] parts = snakeOrCamel.split("_");
        StringBuilder sb = new StringBuilder(parts[0]);
        for (int i = 1; i < parts.length; i++) {
            if (parts[i].isEmpty()) {
                continue;
            }
            sb.append(Character.toUpperCase(parts[i].charAt(0))).append(parts[i].substring(1));
        }
        return sb.toString();
    }

    private static String toSnakeCase(String camel) {
        StringBuilder sb = new StringBuilder();
        for (char c : camel.toCharArray()) {
            if (Character.isUpperCase(c)) {
                sb.append('_').append(Character.toLowerCase(c));
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    private static String capitalize(String s) {
        if (s.isEmpty()) {
            return s;
        }
        return Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }
}
