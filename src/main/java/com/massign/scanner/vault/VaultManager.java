package com.massign.scanner.vault;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

public class VaultManager {

    public interface Listener {
        void onVaultChanged(List<VaultEntry> entries);
    }

    private final List<VaultEntry> entries = new ArrayList<>();
    private final List<Listener> listeners = new CopyOnWriteArrayList<>();

    public synchronized List<VaultEntry> entries() {
        return Collections.unmodifiableList(new ArrayList<>(entries));
    }

    public synchronized void addAll(List<VaultEntry> newEntries) {
        List<VaultEntry> deduped = VaultDeduplicator.dedupeAgainst(entries, newEntries);
        entries.addAll(deduped);
        notifyListeners();
    }

    public synchronized void add(VaultEntry entry) {
        addAll(List.of(entry));
    }

    public synchronized void update(VaultEntry updated) {
        for (int i = 0; i < entries.size(); i++) {
            if (entries.get(i).id().equals(updated.id())) {
                entries.set(i, updated);
                break;
            }
        }
        notifyListeners();
    }

    public synchronized void remove(String id) {
        entries.removeIf(e -> e.id().equals(id));
        notifyListeners();
    }

    public synchronized void clear() {
        entries.clear();
        notifyListeners();
    }

    public void addListener(Listener listener) {
        listeners.add(listener);
    }

    private void notifyListeners() {
        List<VaultEntry> snapshot = entries();
        for (Listener l : listeners) {
            l.onVaultChanged(snapshot);
        }
    }
}
