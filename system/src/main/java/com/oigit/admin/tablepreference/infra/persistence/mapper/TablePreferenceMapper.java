package com.oigit.admin.tablepreference.infra.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.oigit.admin.tablepreference.infra.persistence.entity.TablePreferenceEntity;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface TablePreferenceMapper extends BaseMapper<TablePreferenceEntity> {
    // 唯一键串行化同一偏好的并发保存，最后一次写入生效。
    @Insert("""
            insert into sys_user_table_preference
                (user_id, table_id, preference_type, content_json, schema_version, create_by, update_by)
            values (#{userId}, #{tableId}, #{preferenceType}, #{contentJson}, #{schemaVersion}, #{createBy}, #{updateBy})
            on duplicate key update content_json = #{contentJson}, schema_version = #{schemaVersion},
                update_by = #{updateBy}, update_time = current_timestamp, version = version + 1
            """)
    void upsert(TablePreferenceEntity entity);

    @Update("""
            update sys_user_table_preference set deleted = id, update_by = #{userId},
                update_time = current_timestamp, version = version + 1
            where user_id = #{userId} and table_id = #{tableId} and preference_type = #{type} and deleted = 0
            """)
    void clearOwned(@Param("userId") long userId, @Param("tableId") String tableId, @Param("type") String type);
}
