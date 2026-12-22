package com.studyquest.system;

import java.io.ObjectInputFilter;

/** Sumber tunggal filter deserialisasi Java untuk GameState dan FileDataRepository. */
final class SerializationFilter {
    static final String PATTERN =
            "maxdepth=64;maxrefs=100000;maxbytes=10485760;com.studyquest.**;java.base/*;!*";

    private SerializationFilter() {
    }

    static ObjectInputFilter create() {
        return ObjectInputFilter.Config.createFilter(PATTERN);
    }
}
