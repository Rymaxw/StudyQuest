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

        assertTrue(catalogSize > 0);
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
        controller.logout();
        controller.login("second", "sample");
        var second = controller.getState();
        second.rewire();
        second.rewire();
        assertFalse(second.getShop().getCatalog().isEmpty());
        assertSame(second.getStats(), second.getTracker().getStats());
        assertEquals(0, second.getStats().getTotalXpEarned());
        assertTrue(second.getTracker().getUnlocked().isEmpty());
    }

    @Test
    void recoveredProgressUsesLastGoodCopyAndDoesNotOverwriteItWithCorruptData() throws IOException {
        var repository = new FileDataRepository(directory);
        var state = new GameState(new User("student", "fixture"));
        state.getTracker().onEvent(DONE);
        var active = directory.resolve("student.dat");
        var backup = directory.resolve("student.dat.bak");
        var temporary = directory.resolve("student.dat.tmp");
        repository.save(state);
        byte[] previous = Files.readAllBytes(active);
        assertFalse(Files.exists(temporary));
        assertFalse(Files.exists(backup));

        state.getTracker().onEvent(DONE);
        repository.save(state);
        assertFalse(Files.exists(temporary));
        assertArrayEquals(previous, Files.readAllBytes(backup));
        Files.writeString(active, "rusak");

        GameState recovered = repository.load("student");
        assertTrue(recovered.isRecoveredFromBackup());
        assertEquals(1, recovered.getStats().getTotalCompleted());
        assertEquals(DAY, recovered.getTracker().getUnlocked().getFirst().getUnlockedDate());
        assertEquals("rusak", Files.readString(active));
        recovered.getTracker().onEvent(DONE);
        repository.save(recovered);
        assertArrayEquals(previous, Files.readAllBytes(backup));
        assertFalse(Files.exists(temporary));
        GameState reloaded = repository.load("student");
        assertEquals(2, reloaded.getStats().getTotalCompleted());
        assertFalse(reloaded.isRecoveredFromBackup());

        byte[] corruptActive = {1, 2, 3};
        byte[] corruptBackup = {4, 5, 6};
        Files.write(active, corruptActive);
        Files.write(backup, corruptBackup);
        assertThrows(IOException.class, () -> repository.load("student"));
        assertArrayEquals(corruptActive, Files.readAllBytes(active));
        assertArrayEquals(corruptBackup, Files.readAllBytes(backup));
        assertFalse(Files.exists(temporary));
    }

    @Test
    void legacySaveInitializesShopStatsAndEightAchievements() throws Exception {
        var repository = new FileDataRepository(directory);
        var legacy = new GameState(new User("legacy", "fixture"));
        // Modul 1 saves only the user. Missing fields deserialize as null.
        for (String fieldName : new String[] {"shop", "stats", "tracker"}) {
            var field = GameState.class.getDeclaredField(fieldName);
            field.setAccessible(true);
            field.set(legacy, null);
        }
        repository.save(legacy);

        GameState reloaded = repository.load("legacy");
        reloaded.rewire();
        assertFalse(reloaded.getShop().getCatalog().isEmpty());
        assertSame(reloaded.getStats(), reloaded.getTracker().getStats());
        assertEquals(8, reloaded.getTracker().getLocked().size());
        assertEquals(0, reloaded.getStats().getTotalXpEarned());
        reloaded.getTracker().onEvent(DONE);
        assertEquals(25, reloaded.getStats().getTotalXpEarned());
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
