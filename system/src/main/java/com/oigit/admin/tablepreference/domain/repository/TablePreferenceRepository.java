package com.oigit.admin.tablepreference.domain.repository;

import com.oigit.admin.tablepreference.domain.model.TablePreference;

import java.util.Optional;

public interface TablePreferenceRepository {
    Optional<TablePreference> find(long userId, String tableId, String type);

    int save(long userId, String tableId, String type, String contentJson);

    void clear(long userId, String tableId, String type);
}
