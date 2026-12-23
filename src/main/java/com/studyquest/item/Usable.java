package com.studyquest.item;

import com.studyquest.character.Character;

public interface Usable {
    boolean use(Character character);

    default boolean canUse(Character target) {
        return target != null;
    }
}
