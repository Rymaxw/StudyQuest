package com.studyquest.system;

import static org.junit.jupiter.api.Assertions.*;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class GameEventTest {
    private static final LocalDate DAY = LocalDate.of(2026, 12, 14);

    @Test
    void listenerReceivesOverdueThenLateCompletionInOrder() {
        List<GameEvent> received = new ArrayList<>();
        GameEventListener listener = received::add;
        listener.onEvent(new GameEvent(EventType.QUEST_OVERDUE, 0, DAY, false));
        listener.onEvent(new GameEvent(EventType.QUEST_COMPLETED, 25, DAY.plusDays(1), false));

        assertEquals(EventType.QUEST_OVERDUE, received.getFirst().getType());
        GameEvent completed = received.getLast();
        assertEquals(EventType.QUEST_COMPLETED, completed.getType());
        assertEquals(25, completed.getValue());
        assertEquals(DAY.plusDays(1), completed.getDate());
        assertFalse(completed.isOnTime());
    }

    @Test
    void eventKeepsCompletionDetailsAfterSerialization() throws Exception {
        var buffer = new ByteArrayOutputStream();
        try (var output = new ObjectOutputStream(buffer)) {
            output.writeObject(new GameEvent(EventType.QUEST_COMPLETED, 50, DAY, true));
        }
        try (var input = new ObjectInputStream(new ByteArrayInputStream(buffer.toByteArray()))) {
            GameEvent copy = (GameEvent) input.readObject();
            assertEquals(EventType.QUEST_COMPLETED, copy.getType());
            assertEquals(50, copy.getValue());
            assertEquals(DAY, copy.getDate());
            assertTrue(copy.isOnTime());
        }
    }

    @Test
    void rejectsMissingDetailsAndNegativeQuestRewards() {
        assertThrows(NullPointerException.class, () -> new GameEvent(null, 0, DAY, false));
        assertThrows(NullPointerException.class, () -> new GameEvent(EventType.LEVEL_UP, 2, null, false));
        assertThrows(IllegalArgumentException.class, () -> new GameEvent(EventType.QUEST_COMPLETED, -1, DAY, true));
    }
}
