package com.studyquest.system;

import static org.junit.jupiter.api.Assertions.*;

import com.studyquest.character.User;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class StudyProgressTest {
    private static final LocalDate DAY = LocalDate.of(2026, 12, 12);
    private static final GameEvent DONE = new GameEvent(EventType.QUEST_COMPLETED, 25, DAY, true);

    @TempDir Path directory;

    @Test
    void loginRestoresProgressAndTrackerUpdatesTheSameStatsAfterRepeatedRewire() throws IOException {
        var controller = new GameController(new FileDataRepository(directory));
        controller.register("student", "sample");
        controller.createCharacter("Mage", "Pelajar");
        GameEventListener listener = controller.getState().getTracker();
        listener.onEvent(DONE);
        listener.onEvent(new GameEvent(EventType.BOSS_DEFEATED, 0, DAY, false));
        controller.logout();

        var reopened = new GameController(new FileDataRepository(directory));
        reopened.login("STUDENT", "sample");
        var state = reopened.getState();
        int catalogSize = state.getShop().getCatalog().size();
        state.rewire();
        state.rewire();

        assertNotNull(state.getShop().findById("POT_HP"));
        assertEquals(catalogSize, state.getShop().getCatalog().size());
        assertSame(reopened.getStats(), state.getTracker().getStats());
        assertEquals(2, state.getTracker().getUnlocked().size());
        assertEquals(DAY, reopened.getAchievements().getFirst().getUnlockedDate());
        assertEquals(25, reopened.getStats().getWeeklySummary(DAY).get(DAY));
        assertEquals(1, reopened.getStats().getBossesDefeated());

        state.getTracker().onEvent(DONE);
        assertEquals(2, reopened.getStats().getCurrentStreak());
        assertEquals(50, reopened.getStats().getTotalXpEarned());
        reopened.saveNow();
        assertEquals(2, new FileDataRepository(directory).load("student").getStats().getTotalCompleted());
    }

    @Test
    void oneAccountCannotSeeAnotherAccountsAchievements() throws IOException {
        var repository = new InMemoryDataRepository();
        var controller = new GameController(repository);
        assertThrows(IllegalStateException.class, controller::getStats);
        assertThrows(IllegalStateException.class, controller::getAchievements);
        controller.register("first", "sample");
        controller.createCharacter("Archer", "Satu");
        controller.getState().getTracker().onEvent(DONE);
        assertEquals(0, repository.load("first").getStats().getTotalCompleted());
        controller.logout();
        assertThrows(IllegalStateException.class, controller::getStats);

        controller.register("second", "sample");
        assertEquals(0, controller.getStats().getTotalCompleted());
        assertTrue(controller.getAchievements().stream().noneMatch(Achievement::isUnlocked));
        controller.logout();
        controller.login("first", "sample");
        assertEquals(1, controller.getStats().getTotalCompleted());
        assertTrue(controller.getAchievements().getFirst().isUnlocked());
    }

    @Test
    void recoveredProgressUsesLastGoodCopyAndDoesNotOverwriteItWithCorruptData() throws IOException {
        var repository = new FileDataRepository(directory);
        var state = new GameState(new User("student", "fixture"));
        state.getTracker().onEvent(DONE);
        repository.save(state);
        state.getTracker().onEvent(DONE);
        repository.save(state);
        var active = directory.resolve("student.dat");
        var backup = directory.resolve("student.dat.bak");
        byte[] previous = Files.readAllBytes(backup);
        Files.writeString(active, "rusak");

        GameState recovered = repository.load("student");
        assertTrue(recovered.isRecoveredFromBackup());
        assertEquals(1, recovered.getStats().getTotalCompleted());
        assertEquals(DAY, recovered.getTracker().getUnlocked().getFirst().getUnlockedDate());
        assertEquals("rusak", Files.readString(active));
        recovered.getTracker().onEvent(DONE);
        repository.save(recovered);
        assertArrayEquals(previous, Files.readAllBytes(backup));
        assertEquals(2, repository.load("student").getStats().getTotalCompleted());
        assertFalse(repository.load("student").isRecoveredFromBackup());
    }

    @Test
    void unusableSaveDirectoryDoesNotReplaceExistingFile() throws IOException {
        Path blocked = Files.writeString(directory.resolve("blocked"), "tetap");
        var repository = new FileDataRepository(blocked);
        var state = new GameState(new User("student", "fixture"));
        state.getTracker().onEvent(DONE);
        assertThrows(IOException.class, () -> repository.save(state));
        assertEquals("tetap", Files.readString(blocked));
        assertEquals(1, state.getStats().getTotalCompleted());
    }
}
