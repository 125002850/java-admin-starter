package com.oigit.admin.tablepreference.infra.persistence.repository;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.oigit.admin.tablepreference.domain.model.TablePreference;
import com.oigit.admin.tablepreference.domain.repository.TablePreferenceRepository;
import com.oigit.admin.tablepreference.infra.persistence.entity.TablePreferenceEntity;
import com.oigit.admin.tablepreference.infra.persistence.mapper.TablePreferenceMapper;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public class MybatisTablePreferenceRepository implements TablePreferenceRepository {
    private final TablePreferenceMapper mapper;

    public MybatisTablePreferenceRepository(TablePreferenceMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public Optional<TablePreference> find(long userId, String tableId, String type) {
        return Optional.ofNullable(mapper.selectOne(Wrappers.<TablePreferenceEntity>lambdaQuery()
                .eq(TablePreferenceEntity::getUserId, userId)
                .eq(TablePreferenceEntity::getTableId, tableId)
                .eq(TablePreferenceEntity::getPreferenceType, type)))
                .map(row -> new TablePreference(row.getContentJson(), row.getSchemaVersion(), row.getVersion()));
    }

    @Override
    public int save(long userId, String tableId, String type, String contentJson) {
        var entity = new TablePreferenceEntity();
        entity.setUserId(userId);
        entity.setTableId(tableId);
        entity.setPreferenceType(type);
        entity.setContentJson(contentJson);
        entity.setSchemaVersion(TablePreference.CURRENT_SCHEMA);
        mapper.upsert(entity);
        return find(userId, tableId, type).orElseThrow().version();
    }

    @Override
    public void clear(long userId, String tableId, String type) {
        mapper.clearOwned(userId, tableId, type);
    }
}
