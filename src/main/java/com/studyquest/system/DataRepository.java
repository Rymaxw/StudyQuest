package com.studyquest.system;

import java.io.IOException;

public interface DataRepository {
    void save(GameState state) throws IOException;
    /** Kegagalan muat tidak boleh membuat atau menimpa data akun yang ada. */
    GameState load(String username) throws IOException;
    boolean exists(String username);
}
