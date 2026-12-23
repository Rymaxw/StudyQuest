package com.studyquest.battle;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public final class BattleLog {
    private final List<String> entries = new ArrayList<>();

    public void add(String entry) {
        entries.add(Objects.requireNonNull(entry, "Entri log wajib diisi."));
    }

    public List<String> getEntries() {
        return List.copyOf(entries);
    }

    public void clear() {
        entries.clear();
    }

    public boolean isEmpty() {
        return entries.isEmpty();
    }
}
