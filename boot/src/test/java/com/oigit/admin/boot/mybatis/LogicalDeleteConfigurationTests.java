package com.oigit.admin.boot.mybatis;

import com.baomidou.mybatisplus.autoconfigure.MybatisPlusProperties;
import com.oigit.admin.boot.AdminBootApplication;
import com.oigit.admin.core.enums.EnableStatusEnum;
import com.oigit.admin.schedule.infra.persistence.entity.ScheduleJobEntity;
import com.oigit.admin.schedule.infra.persistence.mapper.ScheduleJobMapper;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(classes = AdminBootApplication.class)
@ActiveProfiles("test")
class LogicalDeleteConfigurationTests {

    @Autowired
    private MybatisPlusProperties mybatisPlusProperties;

    @Autowired
    private ScheduleJobMapper jobs;

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void test_profile_should_use_microsecond_precision_for_logical_delete() {
        MybatisPlusProperties.CoreConfiguration configuration = mybatisPlusProperties.getConfiguration();

        assertThat(mybatisPlusProperties.getGlobalConfig()).isNotNull();
        assertThat(mybatisPlusProperties.getGlobalConfig().getDbConfig()).isNotNull();
        assertThat(mybatisPlusProperties.getGlobalConfig().getDbConfig().getLogicDeleteField()).isEqualTo("deleted");
        assertThat(mybatisPlusProperties.getGlobalConfig().getDbConfig().getLogicDeleteValue())
                .containsAnyOf("MICROSECOND", "NOW(6)");
        assertThat(mybatisPlusProperties.getGlobalConfig().getDbConfig().getLogicNotDeleteValue()).isEqualTo("0");
        assertThat(configuration).isNotNull();
    }

    @Test
    void sameCodeCanBeRecreatedAndDeletedWithDistinctMicrosecondTombstones() {
        String code = "test-soft-delete-" + UUID.randomUUID();
        try {
            for (int attempt = 0; attempt < 2; attempt++) {
                var job = new ScheduleJobEntity();
                job.setJobCode(code);
                job.setJobName("逻辑删除精度");
                job.setStatus(EnableStatusEnum.DISABLE);
                assertThat(jobs.insert(job)).isEqualTo(1);
                assertThat(jobs.deleteById(job.getId())).isEqualTo(1);
                assertThat(jobs.selectById(job.getId())).isNull();
            }
            var tombstones = jdbc.queryForList(
                    "SELECT deleted FROM sys_schedule_job WHERE job_code = ?", Long.class, code);
            assertThat(tombstones).hasSize(2).doesNotHaveDuplicates()
                    .allMatch(value -> value >= 1_000_000_000_000_000L);
        } finally {
            jdbc.update("DELETE FROM sys_schedule_job WHERE job_code = ?", code);
        }
    }
}
