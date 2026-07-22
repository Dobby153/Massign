package com.massign.scanner;

import burp.api.montoya.persistence.PersistedObject;
import com.massign.scanner.vault.PathSyntax;
import com.massign.scanner.vault.VaultEntry;
import com.massign.scanner.vault.VaultPersistence;
import com.massign.scanner.vault.VaultSource;
import org.junit.jupiter.api.Test;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class VaultPersistenceTest {

    @Test
    void roundTripsVaultEntriesThroughAFakeStringBackedStore() {
        PersistedObject store = fakeStore();

        List<VaultEntry> original = List.of(
                VaultEntry.of("role", "admin", VaultSource.MANUAL_UI),
                VaultEntry.of("role", "admin", "user.profile.role", PathSyntax.JSON_DOTTED, VaultSource.PROXY_HISTORY)
                        .withEnabled(false)
        );

        VaultPersistence.save(store, original);
        List<VaultEntry> restored = VaultPersistence.load(store);

        assertEquals(original.size(), restored.size());
        assertEquals(original.get(0).parameterName(), restored.get(0).parameterName());
        assertEquals(original.get(0).value(), restored.get(0).value());
        assertTrue(restored.get(0).enabled());

        assertEquals("user.profile.role", restored.get(1).path().orElseThrow());
        assertEquals(PathSyntax.JSON_DOTTED, restored.get(1).pathSyntax());
        assertEquals(VaultSource.PROXY_HISTORY, restored.get(1).source());
        assertFalse(restored.get(1).enabled());
    }

    @Test
    void loadReturnsEmptyListWhenNothingWasEverSaved() {
        PersistedObject store = fakeStore();
        assertTrue(VaultPersistence.load(store).isEmpty());
    }

    private static PersistedObject fakeStore() {
        Map<String, String> strings = new HashMap<>();
        InvocationHandler handler = (proxy, method, args) -> {
            switch (method.getName()) {
                case "setString" -> {
                    strings.put((String) args[0], (String) args[1]);
                    return null;
                }
                case "getString" -> {
                    return strings.get((String) args[0]);
                }
                default -> throw new UnsupportedOperationException(method.getName() + " not implemented in fake store");
            }
        };
        return (PersistedObject) Proxy.newProxyInstance(PersistedObject.class.getClassLoader(),
                new Class<?>[]{PersistedObject.class}, handler);
    }
}
