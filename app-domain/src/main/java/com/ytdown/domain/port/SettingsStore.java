package com.ytdown.domain.port;

import java.util.Optional;

/** Armazenamento simples de preferencias do usuario (chave/valor). */
public interface SettingsStore {

    Optional<String> get(String key);

    void put(String key, String value);

    default String get(String key, String defaultValue) {
        return get(key).orElse(defaultValue);
    }
}
