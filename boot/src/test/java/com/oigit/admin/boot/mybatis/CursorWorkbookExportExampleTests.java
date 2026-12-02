package com.oigit.admin.boot.mybatis;

import com.oigit.admin.core.export.model.ExportColumn;
import com.oigit.admin.core.export.model.ExportMeta;
import com.oigit.admin.core.export.model.ExportRenderRequest;
import com.oigit.admin.core.export.model.ExportSheet;
import com.oigit.admin.core.export.model.RenderedExportFile;
import com.oigit.admin.core.export.spi.WorkbookExportHandler;
import com.oigit.admin.export.infra.renderer.XlsxExportRenderer;
import java.io.IOException;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;

/** A runnable example of cursor-based sheets sharing one read-only snapshot. */
@SpringBootTest
@ActiveProfiles("test")
class CursorWorkbookExportExampleTests {

    @Autowired private WorkbookExportHandler<String> handler;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private XlsxExportRenderer renderer;

    @Test
    void everySheetReadsCursorPagesFromTheSameSnapshot() throws Exception {
        String typeCode = "TEST_WORKBOOK_" + UUID.randomUUID();
        try {
            for (int i = 1; i <= 5; i++) {
                jdbc.update("""
                        INSERT INTO sys_dict_item_global (dict_type_code, dict_item_code, dict_item_name)
                        VALUES (?, ?, ?)
                        """, typeCode, "00" + i, "初始名称 " + i);
            }

            try (RenderedExportFile file = handler.renderWorkbook(typeCode, sheets -> {
                assertThat(sheets.get(0).rows().iterator().next().toString()).contains("初始名称 1");
                CompletableFuture.runAsync(() -> jdbc.update("""
                        UPDATE sys_dict_item_global SET dict_item_name = '并发变更'
                        WHERE dict_type_code = ? AND dict_item_code = '005'
                        """, typeCode)).orTimeout(10, TimeUnit.SECONDS).join();

                var request = new ExportRenderRequest();
                request.setFileName("字典对账.xlsx");
                request.setSheets(sheets);
                return renderer.render(request);
            }); var input = file.openInputStream(); var workbook = new XSSFWorkbook(input)) {
                assertThat(workbook.getNumberOfSheets()).isEqualTo(2);
                for (var sheet : workbook) {
                    assertThat(sheet.getLastRowNum()).isEqualTo(5);
                    assertThat(sheet.getRow(1).getCell(0).getStringCellValue()).isEqualTo("001");
                    assertThat(sheet.getRow(5).getCell(1).getStringCellValue()).isEqualTo("初始名称 5");
                }
            }
            assertThat(jdbc.queryForObject("""
                    SELECT dict_item_name FROM sys_dict_item_global
                    WHERE dict_type_code = ? AND dict_item_code = '005'
                    """, String.class, typeCode)).isEqualTo("并发变更");
        } finally {
            jdbc.update("DELETE FROM sys_dict_item_global WHERE dict_type_code = ?", typeCode);
        }
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class ExampleConfiguration {

        @Bean
        WorkbookExportHandler<String> dictionaryWorkbookExample(JdbcTemplate jdbc) {
            return new DictionaryWorkbookExample(jdbc);
        }
    }

    static class DictionaryWorkbookExample implements WorkbookExportHandler<String> {
        private static final int PAGE_SIZE = 2; // Keep the example small while exercising multiple pages.
        private final JdbcTemplate jdbc;

        DictionaryWorkbookExample(JdbcTemplate jdbc) {
            this.jdbc = jdbc;
        }

        @Override public String sceneCode() { return "example.dictionary-workbook"; }

        @Override public String sceneName() { return "字典对账"; }

        @Override public Class<String> queryType() { return String.class; }

        @Override public void validate(String typeCode) {
            if (typeCode == null || typeCode.isBlank()) {
                throw new IllegalArgumentException("字典类型不能为空");
            }
        }

        @Override public ExportMeta buildMeta(String typeCode) {
            var meta = new ExportMeta();
            meta.setFileName("字典对账.xlsx");
            meta.setFileType("xlsx");
            return meta;
        }

        @Override
        @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
        public RenderedExportFile renderWorkbook(String typeCode, WorkbookRenderer render) throws IOException {
            // The renderer consumes both iterators here, before the transaction closes.
            return render.apply(querySheets(typeCode));
        }

        @Override
        public List<ExportSheet> querySheets(String typeCode) {
            var columns = List.of(new ExportColumn("code", "编码", 0), new ExportColumn("name", "名称", 1));
            return List.of(
                    new ExportSheet("数据", columns, rows(typeCode)),
                    new ExportSheet("核对", columns, rows(typeCode)));
        }

        private Iterable<Map<String, Object>> rows(String typeCode) {
            return () -> new Iterator<>() {
                private long afterId;
                private boolean exhausted;
                private Iterator<Map<String, Object>> batch = List.<Map<String, Object>>of().iterator();

                @Override
                public boolean hasNext() {
                    if (!batch.hasNext() && !exhausted) {
                        var page = jdbc.queryForList("""
                                SELECT id, dict_item_code AS code, dict_item_name AS name
                                FROM sys_dict_item_global
                                WHERE dict_type_code = ? AND deleted = 0 AND id > ?
                                ORDER BY id
                                LIMIT ?
                                """, typeCode, afterId, PAGE_SIZE);
                        batch = page.iterator();
                        exhausted = page.size() < PAGE_SIZE;
                    }
                    return batch.hasNext();
                }

                @Override
                public Map<String, Object> next() {
                    if (!hasNext()) {
                        throw new NoSuchElementException();
                    }
                    var row = batch.next();
                    afterId = ((Number) row.get("id")).longValue();
                    return row;
                }
            };
        }
    }
}
