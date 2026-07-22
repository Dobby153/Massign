package com.massign.scanner.vault;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class VaultJsonSchemaTest {

    @Test
    void writeThenParseRoundTripsParameterValueAndPath() {
        List<VaultEntry> original = List.of(
                VaultEntry.of("role", "admin", VaultSource.MANUAL_UI),
                VaultEntry.of("role", "admin", "user.profile.role", PathSyntax.JSON_DOTTED, VaultSource.PROXY_HISTORY)
        );

        String json = VaultJsonSchema.write(original);
        VaultJsonSchema.ImportResult reimported = VaultJsonSchema.parse(json);

        assertTrue(reimported.warnings().isEmpty());
        assertEquals(2, reimported.entries().size());

        assertEquals("role", reimported.entries().get(0).parameterName());
        assertEquals("admin", reimported.entries().get(0).value());
        assertTrue(reimported.entries().get(0).path().isEmpty());

        assertEquals("user.profile.role", reimported.entries().get(1).path().orElseThrow());
        assertEquals(PathSyntax.JSON_DOTTED, reimported.entries().get(1).pathSyntax());
    }

    @Test
    void writeOmitsPathFieldWhenEntryHasNone() {
        String json = VaultJsonSchema.write(List.of(VaultEntry.of("isAdmin", "true", VaultSource.MANUAL_UI)));
        assertFalse(json.contains("\"path\""));
    }

    @Test
    void writeEmptyListProducesEmptyArray() {
        assertEquals("[ ]", VaultJsonSchema.write(List.of()).replaceAll("\\s+", " ").trim());
    }
}
