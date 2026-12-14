package com.oigit.admin.boot.tablepreference;

import com.oigit.admin.core.exception.BizException;
import com.oigit.admin.core.operator.OperatorContext;
import com.oigit.admin.tablepreference.app.TablePreferenceAppService;
import com.oigit.admin.tablepreference.dto.req.TableColumnOrderSaveReqDTO;
import com.oigit.admin.tablepreference.dto.req.TableSortItemReqDTO;
import com.oigit.admin.tablepreference.dto.req.TableSortSaveReqDTO;
import com.oigit.admin.tablepreference.enums.TableSortErrorCode;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
class TableSortIntegrationTests {
    private static final String TABLE_ID = "business-info-list";

    @Autowired
    private TablePreferenceAppService appService;
    @Autowired
    private JdbcTemplate jdbc;

    @BeforeEach
    void setUp() {
        jdbc.update("delete from sys_user_table_preference where user_id in (901, 902)");
        OperatorContext.set(901L, "test", null);
    }

    @AfterEach
    void tearDown() {
        OperatorContext.clear();
    }

    @Test
    void savesSortingForCurrentUserAndKeepsOtherUsersIsolated() {
        assertThat(appService.getTableSort(TABLE_ID).isSaved()).isFalse();

        var saved = appService.save(request(item("customerName", false), item("overdueAmount", true)));

        assertThat(saved.isSaved()).isTrue();
        assertThat(saved.getSorting()).extracting(item -> item.getId()).containsExactly("customerName", "overdueAmount");
        assertThat(saved.getSorting().get(1).getDesc()).isTrue();
        assertThat(saved.getVersion()).isZero();

        OperatorContext.set(902L, "other", null);
        assertThat(appService.getTableSort(TABLE_ID).isSaved()).isFalse();

        OperatorContext.set(901L, "test", null);
        var updated = appService.save(request(item("customerName", true)));
        assertThat(updated.getVersion()).isEqualTo(1);
        assertThat(updated.getSorting()).hasSize(1);
        assertThat(appService.getTableSort(TABLE_ID).getSorting().get(0).getDesc()).isTrue();
    }

    @Test
    void clearRemovesPreferenceAndAllowsSavingAgain() {
        appService.save(request(item("customerName", false)));
        appService.clearTableSort(TABLE_ID);
        assertThat(appService.getTableSort(TABLE_ID).isSaved()).isFalse();

        appService.clearTableSort(TABLE_ID);
        var saved = appService.save(request(List.of()));
        assertThat(saved.isSaved()).isTrue();
        assertThat(saved.getSorting()).isEmpty();
        assertThat(appService.getTableSort(TABLE_ID).getSorting()).isEmpty();
    }

    @Test
    void rejectsDuplicateColumnsAndMissingUser() {
        assertThatThrownBy(() -> appService.save(request(item("customerName", false), item("customerName", true))))
                .isInstanceOf(BizException.class)
                .extracting(ex -> ((BizException) ex).getErrorCode())
                .isEqualTo(TableSortErrorCode.SORTING_DUPLICATED);

        OperatorContext.clear();
        assertThatThrownBy(() -> appService.getTableSort(TABLE_ID))
                .isInstanceOf(BizException.class)
                .extracting(ex -> ((BizException) ex).getErrorCode())
                .isEqualTo(TableSortErrorCode.USER_REQUIRED);
    }

    @Test
    void ignoresUnknownSchemaAndCorruptPayload() {
        appService.save(request(item("customerName", false)));
        jdbc.update("update sys_user_table_preference set schema_version = 2 where user_id = 901 and deleted = 0");
        assertThat(appService.getTableSort(TABLE_ID).isSaved()).isFalse();

        jdbc.update("update sys_user_table_preference set schema_version = 1, content_json = '{\"id\":\"customerName\"}' "
                + "where user_id = 901 and deleted = 0");
        assertThat(appService.getTableSort(TABLE_ID).isSaved()).isFalse();
    }

    @Test
    void savesColumnOrderForCurrentUserOnly() {
        assertThat(appService.getTableColumnOrder(TABLE_ID).isSaved()).isFalse();

        var saved = appService.save(columnOrder("customerName", "overdueAmount"));

        assertThat(saved.isSaved()).isTrue();
        assertThat(saved.getColumnOrder()).containsExactly("customerName", "overdueAmount");
        assertThat(saved.getLayoutVersion()).isEqualTo(1);
        assertThat(saved.getVersion()).isZero();

        OperatorContext.set(902L, "other", null);
        assertThat(appService.getTableColumnOrder(TABLE_ID).isSaved()).isFalse();

        OperatorContext.set(901L, "test", null);
        assertThat(appService.getTableColumnOrder(TABLE_ID).getColumnOrder())
                .containsExactly("customerName", "overdueAmount");
    }

    @Test
    void clearColumnOrderAllowsSavingAgainAndRejectsDuplicates() {
        appService.save(columnOrder("customerName", "overdueAmount"));
        appService.clearTableColumnOrder(TABLE_ID);
        assertThat(appService.getTableColumnOrder(TABLE_ID).isSaved()).isFalse();

        appService.clearTableColumnOrder(TABLE_ID);
        var saved = appService.save(columnOrder());
        assertThat(saved.isSaved()).isTrue();
        assertThat(saved.getColumnOrder()).isEmpty();

        var duplicated = columnOrder("customerName", "customerName");
        assertThatThrownBy(() -> appService.save(duplicated))
                .isInstanceOf(BizException.class)
                .extracting(ex -> ((BizException) ex).getErrorCode())
                .isEqualTo(TableSortErrorCode.COLUMN_ORDER_DUPLICATED);
    }

    @Test
    void ignoresColumnOrderWhenSchemaOrPayloadIsInvalid() {
        appService.save(columnOrder("customerName"));
        jdbc.update("update sys_user_table_preference set schema_version = 2 where user_id = 901 and deleted = 0");
        assertThat(appService.getTableColumnOrder(TABLE_ID).isSaved()).isFalse();

        jdbc.update("update sys_user_table_preference set schema_version = 1, content_json = '\"customerName\"' "
                + "where user_id = 901 and deleted = 0");
        assertThat(appService.getTableColumnOrder(TABLE_ID).isSaved()).isFalse();
    }

    private static TableColumnOrderSaveReqDTO columnOrder(String... columnIds) {
        var request = new TableColumnOrderSaveReqDTO();
        request.setTableId(TABLE_ID);
        request.setLayoutVersion(1);
        request.setColumnOrder(List.of(columnIds));
        return request;
    }

    private static TableSortSaveReqDTO request(TableSortItemReqDTO... items) {
        return request(List.of(items));
    }

    private static TableSortSaveReqDTO request(List<TableSortItemReqDTO> items) {
        var request = new TableSortSaveReqDTO();
        request.setTableId(TABLE_ID);
        request.setSorting(items);
        return request;
    }

    private static TableSortItemReqDTO item(String id, boolean desc) {
        var item = new TableSortItemReqDTO();
        item.setId(id);
        item.setDesc(desc);
        return item;
    }

    @Test
    void isolatesKindsAndTablesAndRejectsInvalidNestedItems() {
        appService.save(columnOrder("id"));
        appService.save(request(item("id", true)));
        appService.clearTableSort(TABLE_ID);
        assertThat(appService.getTableColumnOrder(TABLE_ID).getColumnOrder()).containsExactly("id");
        assertThat(appService.getTableColumnOrder("another").isSaved()).isFalse();
        assertThatThrownBy(() -> appService.save(request(item("bad column", true))))
                .isInstanceOf(BizException.class);
        assertThat(jdbc.queryForObject("select create_by from sys_user_table_preference "
                + "where user_id = 901 and deleted = 0", Long.class)).isEqualTo(901L);
    }

    @Test
    void concurrentFirstSavesKeepOneActivePreference() throws Exception {
        var pool = java.util.concurrent.Executors.newFixedThreadPool(2);
        var start = new java.util.concurrent.CountDownLatch(1);
        try {
            var writes = List.of("name", "date").stream().map(column -> pool.submit(() -> {
                OperatorContext.set(901L, "test", null);
                try {
                    start.await();
                    return appService.save(columnOrder(column)).getVersion();
                } finally {
                    OperatorContext.clear();
                }
            })).toList();
            start.countDown();
            assertThat(List.of(writes.get(0).get(10, java.util.concurrent.TimeUnit.SECONDS),
                    writes.get(1).get(10, java.util.concurrent.TimeUnit.SECONDS))).containsExactlyInAnyOrder(0, 1);
            assertThat(appService.getTableColumnOrder(TABLE_ID).getVersion()).isEqualTo(1);
        } finally {
            pool.shutdownNow();
        }
    }
}
