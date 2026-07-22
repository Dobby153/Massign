package com.massign.scanner.inject;

public record InjectionOptions(
        boolean overrideExisting,
        boolean createMissingPath,
        boolean injectQueryString,
        boolean injectBody,
        boolean injectAtAllLevels,
        boolean injectCookie
) {
    public static InjectionOptions defaults() {
        return new InjectionOptions(false, false, true, true, false, false);
    }
}
