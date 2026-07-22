package com.massign.scanner.chain;

public record ExtractionRule(String parameterName, Source source, String regex) {

    public enum Source {
        REQUEST, RESPONSE
    }

    public boolean isActive() {
        return parameterName != null && !parameterName.isBlank() && regex != null && !regex.isBlank();
    }
}
