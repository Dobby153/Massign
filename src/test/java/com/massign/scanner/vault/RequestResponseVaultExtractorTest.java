package com.massign.scanner.vault;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class RequestResponseVaultExtractorTest {

    @Test
    void extractsTopLevelAndNestedJsonFields() {
        String json = "{\"name\":\"bob\",\"role\":\"user\",\"profile\":{\"age\":30,\"admin\":false}}";
        List<VaultEntry> entries = RequestResponseVaultExtractor.extractJsonFields(json);

        assertEquals(4, entries.size());
        assertTrue(entries.stream().anyMatch(e -> e.parameterName().equals("name") && e.value().equals("bob")));
        assertTrue(entries.stream().anyMatch(e -> e.parameterName().equals("role") && e.value().equals("user")));
        assertTrue(entries.stream().anyMatch(e -> e.parameterName().equals("age") && e.value().equals("30")));
        assertTrue(entries.stream().anyMatch(e -> e.parameterName().equals("admin") && e.value().equals("false")));
        assertTrue(entries.stream().allMatch(e -> e.source() == VaultSource.FETCHED));
    }

    @Test
    void walksArraysOfObjects() {
        String json = "{\"items\":[{\"id\":1},{\"id\":2}]}";
        List<VaultEntry> entries = RequestResponseVaultExtractor.extractJsonFields(json);

        assertEquals(2, entries.size());
        assertTrue(entries.stream().allMatch(e -> e.parameterName().equals("id")));
    }

    @Test
    void skipsNullValuesAndReturnsEmptyForInvalidJson() {
        assertTrue(RequestResponseVaultExtractor.extractJsonFields("{\"x\":null}").isEmpty());
        assertTrue(RequestResponseVaultExtractor.extractJsonFields("not json").isEmpty());
        assertTrue(RequestResponseVaultExtractor.extractJsonFields("").isEmpty());
    }
}
