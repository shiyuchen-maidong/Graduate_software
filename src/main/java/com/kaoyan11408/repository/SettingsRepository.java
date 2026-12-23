package com.kaoyan11408.repository;

import java.util.Optional;

public interface SettingsRepository {
    Optional<String> find(String key);

    void save(String key, String value);
}
