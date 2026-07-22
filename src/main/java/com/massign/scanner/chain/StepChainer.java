package com.massign.scanner.chain;

import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

public final class StepChainer {

    private static final Pattern PLACEHOLDER_PATTERN = Pattern.compile("\\{\\{([A-Za-z_][A-Za-z0-9_]*)}}");

    private StepChainer() {
    }

    public static Set<String> referencedPlaceholders(String rawRequestText) {
        Set<String> result = new LinkedHashSet<>();
        if (rawRequestText == null) {
            return result;
        }
        Matcher matcher = PLACEHOLDER_PATTERN.matcher(rawRequestText);
        while (matcher.find()) {
            result.add(matcher.group(1));
        }
        return result;
    }

    public static Optional<String> extract(String regex, String rawText) {
        if (regex == null || regex.isBlank() || rawText == null) {
            return Optional.empty();
        }
        try {
            Matcher matcher = Pattern.compile(regex).matcher(rawText);
            if (!matcher.find()) {
                return Optional.empty();
            }
            String value = matcher.groupCount() >= 1 ? matcher.group(1) : matcher.group();
            return Optional.ofNullable(value);
        } catch (PatternSyntaxException e) {
            return Optional.empty();
        }
    }

    public static String substitute(String rawRequestText, Map<String, String> capturedValues) {
        if (rawRequestText == null || capturedValues == null || capturedValues.isEmpty()) {
            return rawRequestText;
        }
        String result = rawRequestText;
        for (Map.Entry<String, String> entry : capturedValues.entrySet()) {
            result = result.replace(placeholder(entry.getKey()), entry.getValue());
        }
        return result;
    }

    public static String placeholder(String parameterName) {
        return "{{" + parameterName + "}}";
    }
}
