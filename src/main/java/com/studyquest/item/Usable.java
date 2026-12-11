package com.studyquest.item;

import com.studyquest.character.Character;

public interface Usable {
    /**
     * Menggunakan item pada karakter target.
     *
     * @param character karakter penerima efek
     * @return true jika item berhasil dipakai
     */
    boolean use(Character character);

    /**
     * Memeriksa apakah item dapat digunakan oleh karakter target.
     *
     * @param target karakter target
     * @return true jika memenuhi syarat pemakaian
     */
    default boolean canUse(Character target) {
        return target != null;
    }
}
