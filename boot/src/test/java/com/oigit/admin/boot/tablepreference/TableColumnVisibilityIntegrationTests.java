package com.oigit.admin.boot.tablepreference;

import com.oigit.admin.core.exception.BizException;
import com.oigit.admin.core.operator.OperatorContext;
import com.oigit.admin.tablepreference.app.TablePreferenceAppService;
import com.oigit.admin.tablepreference.dto.req.TableColumnVisibilityItemReqDTO;
import com.oigit.admin.tablepreference.dto.rsp.TableColumnVisibilityItemRspDTO;
import com.oigit.admin.tablepreference.dto.req.TableColumnVisibilitySaveReqDTO;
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
class TableColumnVisibilityIntegrationTests {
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
    void savesVisibilityForCurrentUserOnly() {
        assertThat(appService.getTableColumnVisibility(TABLE_ID).isSaved()).isFalse();

        var saved = appService.save(request(item("customerName", true), item("traceId", false)));

        assertThat(saved.isSaved()).isTrue();
        assertThat(saved.getVisibility()).extracting(TableColumnVisibilityItemRspDTO::getId)
                .containsExactly("customerName", "traceId");
        assertThat(saved.getVisibility().get(1).getVisible()).isFalse();
        assertThat(saved.getLayoutVersion()).isEqualTo(1);
        assertThat(saved.getVersion()).isZero();

        OperatorContext.set(902L, "other", null);
        assertThat(appService.getTableColumnVisibility(TABLE_ID).isSaved()).isFalse();

        OperatorContext.set(901L, "test", null);
        var updated = appService.save(request(item("customerName", false)));
        assertThat(updated.getVersion()).isEqualTo(1);
        assertThat(appService.getTableColumnVisibility(TABLE_ID).getVisibility()).hasSize(1);
    }

    @Test
    void clearRemovesPreferenceAndAllowsSavingAgain() {
        appService.save(request(item("customerName", false)));
        appService.clearTableColumnVisibility(TABLE_ID);
        assertThat(appService.getTableColumnVisibility(TABLE_ID).isSaved()).isFalse();

        appService.clearTableColumnVisibility(TABLE_ID);
        var saved = appService.save(request());
        assertThat(saved.isSaved()).isTrue();
        assertThat(saved.getVisibility()).isEmpty();
        assertThat(appService.getTableColumnVisibility(TABLE_ID).getVisibility()).isEmpty();
    }

    @Test
    void rejectsDuplicateColumnsAndMissingUser() {
        assertThatThrownBy(() -> appService.save(request(item("customerName", true), item("customerName", false))))
                .isInstanceOf(BizException.class)
                .extracting(ex -> ((BizException) ex).getErrorCode())
                .isEqualTo(TableSortErrorCode.COLUMN_VISIBILITY_DUPLICATED);

        OperatorContext.clear();
        assertThatThrownBy(() -> appService.getTableColumnVisibility(TABLE_ID))
                .isInstanceOf(BizException.class)
                .extracting(ex -> ((BizException) ex).getErrorCode())
                .isEqualTo(TableSortErrorCode.COLUMN_VISIBILITY_USER_REQUIRED);
    }

    @Test
    void ignoresUnknownSchemaAndCorruptPayload() {
        appService.save(request(item("customerName", true)));
        jdbc.update("update sys_user_table_preference set schema_version = 2 "
                + "where user_id = 901 and deleted = 0");
        assertThat(appService.getTableColumnVisibility(TABLE_ID).isSaved()).isFalse();

        jdbc.update("update sys_user_table_preference set schema_version = 1, content_json = '{}' "
                + "where user_id = 901 and deleted = 0");
        assertThat(appService.getTableColumnVisibility(TABLE_ID).isSaved()).isFalse();
    }

    private static TableColumnVisibilitySaveReqDTO request(TableColumnVisibilityItemReqDTO... items) {
        var request = new TableColumnVisibilitySaveReqDTO();
        request.setTableId(TABLE_ID);
        request.setLayoutVersion(1);
        request.setVisibility(List.of(items));
        return request;
    }

    private static TableColumnVisibilityItemReqDTO item(String id, boolean visible) {
        var item = new TableColumnVisibilityItemReqDTO();
        item.setId(id);
        item.setVisible(visible);
        return item;
    }
}
