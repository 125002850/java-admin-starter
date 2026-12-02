package com.oigit.admin.boot.mybatis;

import com.oigit.admin.core.dict.GlobalDictItemReferenceChecker;
import com.oigit.admin.core.enums.EnableStatusEnum;
import com.oigit.admin.core.exception.BizException;
import com.oigit.admin.dict.app.DictAppService;
import com.oigit.admin.dict.dto.req.GlobalDictItemDeleteReqDTO;
import com.oigit.admin.dict.dto.req.GlobalDictItemUpdateReqDTO;
import com.oigit.admin.dict.dto.req.GlobalDictTypeUpdateReqDTO;
import com.oigit.admin.dict.enums.DictErrorCode;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
class GlobalDictReferenceIntegrationTests {

    @Autowired private DictAppService dictionaries;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private PlatformTransactionManager transactions;

    private final String typeCode = "REF_" + UUID.randomUUID();
    private Long itemId;

    @BeforeEach
    void setupDictionary() {
        jdbc.execute("""
                CREATE TABLE IF NOT EXISTS template_test_dict_reference (
                    dict_type_code VARCHAR(64) NOT NULL,
                    dict_item_code VARCHAR(64) NOT NULL,
                    PRIMARY KEY (dict_type_code, dict_item_code)
                )
                """);
        jdbc.update("INSERT INTO sys_dict_type_global (dict_type_code, dict_type_name) VALUES (?, ?)",
                typeCode, "测试字典");
        jdbc.update("""
                INSERT INTO sys_dict_item_global (dict_type_code, dict_item_code, dict_item_name)
                VALUES (?, 'A', '测试项')
                """, typeCode);
        itemId = jdbc.queryForObject("SELECT id FROM sys_dict_item_global WHERE dict_type_code = ?",
                Long.class, typeCode);
    }

    @AfterEach
    void cleanupDictionary() {
        jdbc.update("DELETE FROM template_test_dict_reference WHERE dict_type_code = ?", typeCode);
        jdbc.update("DELETE FROM sys_dict_item_global WHERE dict_type_code = ?", typeCode);
        jdbc.update("DELETE FROM sys_dict_type_global WHERE dict_type_code = ?", typeCode);
    }

    @Test
    void referencesProtectIdentityAndStatusWhileAllowingLabelUpdates() {
        assertThatThrownBy(() -> dictionaries.requireEnabledItemForReference(typeCode, "A"))
                .isInstanceOf(IllegalTransactionStateException.class);
        new TransactionTemplate(transactions).executeWithoutResult(status -> insertReference());

        dictionaries.updateGlobalItem(update("A", EnableStatusEnum.ENABLE));
        assertReferenced(() -> dictionaries.updateGlobalItem(update("A", EnableStatusEnum.DISABLE)));
        assertReferenced(() -> dictionaries.updateGlobalItem(update("B", EnableStatusEnum.ENABLE)));
        var delete = new GlobalDictItemDeleteReqDTO();
        delete.setIds(List.of(itemId));
        assertReferenced(() -> dictionaries.deleteGlobalItem(delete));

        var rename = new GlobalDictTypeUpdateReqDTO();
        rename.setId(jdbc.queryForObject("SELECT id FROM sys_dict_type_global WHERE dict_type_code = ?",
                Long.class, typeCode));
        rename.setDictTypeCode(typeCode + "_B");
        rename.setDictTypeName("重命名测试字典");
        assertReferenced(() -> dictionaries.updateGlobalType(rename));
    }

    @Test
    void stopWaitsForConcurrentReferenceAndSeesItsCommit() throws Exception {
        var locked = new CountDownLatch(1);
        var commit = new CountDownLatch(1);
        var disableStarted = new CountDownLatch(1);
        var workers = Executors.newFixedThreadPool(2);
        try {
            var insert = workers.submit(() -> new TransactionTemplate(transactions).executeWithoutResult(status -> {
                insertReference();
                locked.countDown();
                await(commit);
            }));
            await(locked);
            var disable = workers.submit(() -> {
                disableStarted.countDown();
                assertReferenced(() -> dictionaries.updateGlobalItem(update("A", EnableStatusEnum.DISABLE)));
            });
            await(disableStarted);
            assertThatThrownBy(() -> disable.get(200, TimeUnit.MILLISECONDS)).isInstanceOf(TimeoutException.class);

            commit.countDown();
            insert.get(10, TimeUnit.SECONDS);
            disable.get(10, TimeUnit.SECONDS);
            assertThat(jdbc.queryForObject("SELECT status FROM sys_dict_item_global WHERE id = ?",
                    String.class, itemId)).isEqualTo("enable");
        } finally {
            commit.countDown();
            workers.shutdownNow();
            workers.awaitTermination(10, TimeUnit.SECONDS);
        }

        jdbc.update("DELETE FROM template_test_dict_reference WHERE dict_type_code = ?", typeCode);
        dictionaries.updateGlobalItem(update("A", EnableStatusEnum.DISABLE));
        assertThatThrownBy(() -> new TransactionTemplate(transactions)
                .executeWithoutResult(status -> insertReference()))
                .isInstanceOf(BizException.class).hasMessage(DictErrorCode.GLOBAL_DICT_ITEM_UNAVAILABLE.getMsg());
    }

    private GlobalDictItemUpdateReqDTO update(String code, EnableStatusEnum status) {
        var request = new GlobalDictItemUpdateReqDTO();
        request.setId(itemId);
        request.setDictTypeCode(typeCode);
        request.setDictItemCode(code);
        request.setDictItemName("调整后的展示名");
        request.setStatus(status);
        return request;
    }

    private void insertReference() {
        dictionaries.requireEnabledItemForReference(typeCode, "A");
        jdbc.update("INSERT INTO template_test_dict_reference (dict_type_code, dict_item_code) VALUES (?, 'A')",
                typeCode);
    }

    private static void assertReferenced(Runnable mutation) {
        assertThatThrownBy(mutation::run).isInstanceOf(BizException.class)
                .hasMessage(DictErrorCode.GLOBAL_DICT_ITEM_REFERENCED.getMsg());
    }

    private static void await(CountDownLatch latch) {
        try {
            assertThat(latch.await(10, TimeUnit.SECONDS)).isTrue();
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new AssertionError(exception);
        }
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class ReferenceFixtureConfiguration {

        @Bean
        GlobalDictItemReferenceChecker fixtureReferenceChecker(JdbcTemplate jdbc) {
            var queries = new NamedParameterJdbcTemplate(jdbc);
            return (typeCode, itemCodes) -> !queries.queryForList("""
                    SELECT dict_item_code FROM template_test_dict_reference
                    WHERE dict_type_code = :typeCode AND dict_item_code IN (:itemCodes)
                    FOR UPDATE
                    """, Map.of("typeCode", typeCode, "itemCodes", itemCodes), String.class).isEmpty();
        }
    }
}
