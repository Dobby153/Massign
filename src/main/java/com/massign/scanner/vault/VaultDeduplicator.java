package com.massign.scanner.vault;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class VaultDeduplicator {

    private VaultDeduplicator() {
    }

    public static List<VaultEntry> dedupeAgainst(List<VaultEntry> existing, List<VaultEntry> incoming) {
        Set<String> seen = new HashSet<>();
        for (VaultEntry e : existing) {
            seen.add(e.dedupeKey());
        }
        List<VaultEntry> result = new ArrayList<>();
        for (VaultEntry e : incoming) {
            if (seen.add(e.dedupeKey())) {
                result.add(e);
            }
        }
        return result;
    }
}
