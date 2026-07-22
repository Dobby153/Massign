package com.massign.scanner;

import burp.api.montoya.MontoyaApi;
import burp.hv.HackvertorExtension;
import com.massign.scanner.hackvertor.HackvertorBridge;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;

import static org.junit.jupiter.api.Assertions.*;

class HackvertorBridgeTest {

    private static final MontoyaApi NOOP_API = noOpMontoyaApi();

    @AfterEach
    void resetSharedConvert() {
        HackvertorExtension.sharedConvert = null;
    }

    @Test
    void resolvesTagsWhenSharedConvertIsPresent() {
        HackvertorExtension.sharedConvert = raw -> raw.replace("<@identity>", "").replace("</@identity>", "") + "-CONVERTED";

        HackvertorBridge bridge = new HackvertorBridge(NOOP_API);
        assertTrue(bridge.isAvailable());
        assertEquals("admin-CONVERTED", bridge.resolve("<@identity>admin</@identity>"));
    }

    @Test
    void leavesValueLiteralWhenSharedConvertIsAbsent() {
        HackvertorExtension.sharedConvert = null;

        HackvertorBridge bridge = new HackvertorBridge(NOOP_API);
        assertFalse(bridge.isAvailable());
        assertEquals("<@url_encode>admin</@url_encode>", bridge.resolve("<@url_encode>admin</@url_encode>"));
    }

    @Test
    void degradesGracefullyWhenConversionThrows() {
        HackvertorExtension.sharedConvert = raw -> {
            throw new RuntimeException("simulated Hackvertor failure");
        };

        HackvertorBridge bridge = new HackvertorBridge(NOOP_API);
        assertTrue(bridge.isAvailable());
        assertEquals("admin", bridge.resolve("admin"), "must fall back to the raw value, not throw");
    }

    @Test
    void becomesAvailableLazilyIfHackvertorLoadsAfterOurBridgeWasConstructed() {
        HackvertorExtension.sharedConvert = null;
        HackvertorBridge bridge = new HackvertorBridge(NOOP_API);
        assertFalse(bridge.isAvailable());

        HackvertorExtension.sharedConvert = raw -> raw + "-LATE";
        assertTrue(bridge.isAvailable(), "should re-check lazily rather than caching unavailability forever");
        assertEquals("admin-LATE", bridge.resolve("admin"));
    }

    private static MontoyaApi noOpMontoyaApi() {
        return (MontoyaApi) Proxy.newProxyInstance(MontoyaApi.class.getClassLoader(),
                new Class<?>[]{MontoyaApi.class}, recursiveNoOpHandler());
    }

    private static InvocationHandler recursiveNoOpHandler() {
        return (proxy, method, args) -> {
            Class<?> returnType = method.getReturnType();
            if (returnType.isInterface()) {
                return Proxy.newProxyInstance(returnType.getClassLoader(), new Class<?>[]{returnType}, recursiveNoOpHandler());
            }
            return null;
        };
    }
}
