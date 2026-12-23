package com.studyquest.system;

import java.io.Serializable;
import java.time.LocalDate;
import java.util.Objects;

public final class GameEvent implements Serializable {
    private static final long serialVersionUID = 1L;

    private final EventType type;
    private final int value;
    private final LocalDate date;
    private final boolean onTime;

    public GameEvent(EventType type, int value, LocalDate date, boolean onTime) {
        this.type = Objects.requireNonNull(type, "Jenis kejadian wajib diisi.");
        this.date = Objects.requireNonNull(date, "Tanggal kejadian wajib diisi.");
        if (type == EventType.QUEST_COMPLETED && value < 0) {
            throw new IllegalArgumentException("XP penyelesaian quest tidak boleh negatif.");
        }
        this.value = value;
        this.onTime = onTime;
    }

    public EventType getType() { return type; }
    public int getValue() { return value; }
    public LocalDate getDate() { return date; }
    public boolean isOnTime() { return onTime; }
}
