package com.studyquest.system;

import com.studyquest.character.User;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.util.HashMap;
import java.util.Map;

/** Hanya untuk uji sesi. Simpan salinan agar perubahan tanpa save tidak ikut termuat. */
final class InMemoryDataRepository implements DataRepository {
    private final Map<String, byte[]> store = new HashMap<>();

    @Override
    public void save(GameState state) throws IOException {
        var bytes = new ByteArrayOutputStream();
        try (var output = new ObjectOutputStream(bytes)) {
            output.writeObject(state);
        }
        store.put(state.getUser().getUsername(), bytes.toByteArray());
    }

    @Override
    public GameState load(String username) throws IOException {
        byte[] bytes = store.get(User.normalizeUsername(username));
        if (bytes == null) {
            throw new IOException("Akun belum tersimpan.");
        }
        try (var input = new ObjectInputStream(new ByteArrayInputStream(bytes))) {
            GameState copy = (GameState) input.readObject();
            copy.rewire();
            return copy;
        } catch (ClassNotFoundException exception) {
            throw new IOException("Data tidak dapat dibaca.", exception);
        }
    }

    @Override
    public boolean exists(String username) {
        return store.containsKey(User.normalizeUsername(username));
    }
}
