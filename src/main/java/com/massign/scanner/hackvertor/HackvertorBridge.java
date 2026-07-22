package com.massign.scanner.hackvertor;

import burp.api.montoya.MontoyaApi;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

public final class HackvertorBridge implements ValueResolver {

    private static final String HACKVERTOR_EXTENSION_CLASS = "burp.hv.HackvertorExtension";
    private static final String SHARED_CONVERT_FIELD = "sharedConvert";

    private final MontoyaApi api;
    private volatile boolean loggedUnavailable = false;
    private volatile Function<String, String> sharedConvert;

    public HackvertorBridge(MontoyaApi api) {
        this.api = api;
        detect();
    }

    public boolean isAvailable() {
        if (sharedConvert == null) {
            detect();
        }
        return sharedConvert != null;
    }

    @Override
    public String resolve(String rawValue) {
        if (rawValue == null || rawValue.isEmpty()) {
            return rawValue;
        }
        if (!isAvailable()) {
            return rawValue;
        }
        try {
            String result = sharedConvert.apply(rawValue);
            return result != null ? result : rawValue;
        } catch (Throwable t) {
            api.logging().logToError("Hackvertor tag conversion failed for a vault value; sending it literally instead.", t);
            return rawValue;
        }
    }

    private synchronized void detect() {
        if (sharedConvert != null) {
            return;
        }
        try {
            Class<?> extensionClass = loadHackvertorExtensionClass();
            Field field = extensionClass.getField(SHARED_CONVERT_FIELD);
            Object value = field.get(null);
            if (value instanceof Function<?, ?> fn) {
                @SuppressWarnings("unchecked")
                Function<String, String> typed = (Function<String, String>) fn;
                sharedConvert = typed;
                loggedUnavailable = false;
            }
        } catch (Throwable t) {
            if (!loggedUnavailable) {
                api.logging().logToOutput("Hackvertor not detected -- tags in vault values will be sent literally.");
                loggedUnavailable = true;
            }
        }
    }

    private Class<?> loadHackvertorExtensionClass() throws ClassNotFoundException {
        ClassNotFoundException last = null;
        for (ClassLoader loader : candidateClassLoaders()) {
            try {
                return Class.forName(HACKVERTOR_EXTENSION_CLASS, true, loader);
            } catch (ClassNotFoundException e) {
                last = e;
            }
        }
        throw last != null ? last : new ClassNotFoundException(HACKVERTOR_EXTENSION_CLASS);
    }

    private List<ClassLoader> candidateClassLoaders() {
        List<ClassLoader> loaders = new ArrayList<>();
        addIfPresent(loaders, HackvertorBridge.class.getClassLoader());
        addIfPresent(loaders, Thread.currentThread().getContextClassLoader());
        addIfPresent(loaders, ClassLoader.getSystemClassLoader());
        return loaders;
    }

    private static void addIfPresent(List<ClassLoader> loaders, ClassLoader loader) {
        if (loader != null && !loaders.contains(loader)) {
            loaders.add(loader);
        }
    }
}
