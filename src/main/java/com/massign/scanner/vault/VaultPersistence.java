package com.massign.scanner.vault;

import burp.api.montoya.persistence.PersistedObject;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.Optional;

public final class VaultPersistence {

    private static final String KEY = "vaultEntriesJson";
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private VaultPersistence() {
    }

    public static void save(PersistedObject store, List<VaultEntry> entries) {
        try {
            List<Dto> dtos = entries.stream().map(VaultPersistence::toDto).toList();
            store.setString(KEY, MAPPER.writeValueAsString(dtos));
        } catch (Exception ignored) {
        }
    }

    public static List<VaultEntry> load(PersistedObject store) {
        try {
            String json = store.getString(KEY);
            if (json == null || json.isBlank()) {
                return List.of();
            }
            List<Dto> dtos = MAPPER.readValue(json, new TypeReference<List<Dto>>() {
            });
            return dtos.stream().map(VaultPersistence::fromDto).toList();
        } catch (Exception e) {
            return List.of();
        }
    }

    private record Dto(String id, String parameterName, String value, String path, String pathSyntax,
                        String source, boolean enabled) {
    }

    private static Dto toDto(VaultEntry e) {
        return new Dto(e.id(), e.parameterName(), e.value(), e.path().orElse(null),
                e.pathSyntax().name(), e.source().name(), e.enabled());
    }

    private static VaultEntry fromDto(Dto d) {
        Optional<String> path = (d.path() == null || d.path().isBlank()) ? Optional.empty() : Optional.of(d.path());
        return new VaultEntry(d.id(), d.parameterName(), d.value(), path,
                PathSyntax.valueOf(d.pathSyntax()), VaultSource.valueOf(d.source()), d.enabled());
    }
}
