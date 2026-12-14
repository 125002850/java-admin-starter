package com.oigit.admin.excel;

import com.oigit.admin.core.exception.BizException;
import com.oigit.admin.dict.dto.rsp.DictOptionRspDTO;
import com.oigit.admin.excel.app.ImportDictLookup;
import com.oigit.admin.excel.app.ImportWorkbookSupport;
import com.oigit.admin.excel.enums.ExcelImportErrorCode;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ImportWorkbookSupportTests {
    private static final List<String> HEADERS = List.of("名称", "日期", "数量", "启用");

    @Test
    void readsTypedValuesAndReportsOriginalRowNumbersAcrossGaps() throws IOException {
        var result = ImportWorkbookSupport.parseRows(sample(), HEADERS, 3,
                cells -> List.of(cells.requiredText("名称"), cells.optionalDate("日期"),
                        cells.optionalInteger("数量"), cells.optionalBoolean("启用")));
        assertThat(result.total()).isEqualTo(3);
        assertThat(result.rows().get(0).rowNumber()).isEqualTo(3);
        assertThat(result.rows().get(0).value()).isEqualTo(List.of("示例", LocalDate.of(2026, 1, 2), 7, true));
        assertThat(result.failures()).extracting(ImportWorkbookSupport.Failure::rowNumber).containsExactly(4, 5);
        assertThat(result.failures().get(0).reason()).contains("日期");
        assertThat(result.failures().get(1).reason()).contains("公式");
    }

    @Test
    void checksLimitBeforeParsingOverflowRowAndCountsFailedRows() {
        var calls = new AtomicInteger();
        assertThatThrownBy(() -> ImportWorkbookSupport.parseRows(sample(), HEADERS, 2, cells -> {
            calls.incrementAndGet();
            return cells.optionalDate("日期");
        })).isInstanceOf(BizException.class).extracting("errorCode").isEqualTo(ExcelImportErrorCode.ROW_LIMIT);
        assertThat(calls.get()).isEqualTo(2);
    }

    @Test
    void rejectsMissingOrDuplicateHeadersAndEmptyTemplates() {
        for (var headers : List.of(List.of("名称"), List.of("名称", "名称"), HEADERS)) {
            var template = ImportWorkbookSupport.buildTemplate("数据", headers);
            assertThatThrownBy(() -> ImportWorkbookSupport.parseRows(
                    new ByteArrayInputStream(template), HEADERS, 5, cells -> cells.requiredText("名称")))
                    .isInstanceOf(BizException.class).extracting("errorCode")
                    .isEqualTo(headers.equals(HEADERS) ? ExcelImportErrorCode.EMPTY : ExcelImportErrorCode.INVALID_HEADER);
        }
    }

    @Test
    void rejectsInvalidAndOversizedInputBeforeProcessingRows() throws IOException {
        var out = new ByteArrayOutputStream();
        try (var zip = new ZipOutputStream(out)) {
            zip.putNextEntry(new ZipEntry("sheet"));
            for (int i = 0; i < 17; i++) {
                zip.write(new byte[1024 * 1024]);
            }
        }
        for (byte[] data : List.of(new byte[6 * 1024 * 1024], out.toByteArray(), new byte[0])) {
            assertThatThrownBy(() -> ImportWorkbookSupport.parseRows(
                    new ByteArrayInputStream(data), HEADERS, 5, cells -> ""))
                    .isInstanceOf(BizException.class).extracting("errorCode")
                    .isEqualTo(data.length == 0 ? ExcelImportErrorCode.INVALID_FILE : ExcelImportErrorCode.FILE_TOO_LARGE);
        }
    }

    @Test
    void dictionaryPrefersCodesAndRejectsDisabledOrAmbiguousNames() {
        var lookup = new ImportDictLookup(List.of(
                new DictOptionRspDTO("A", "普通", "enable", 1),
                new DictOptionRspDTO("B", "普通", "enable", 2),
                new DictOptionRspDTO("C", "禁用", "disable", 3),
                new DictOptionRspDTO("D", "其他", "enable", 4)));
        assertThat(lookup.require("类型", " a ")).isEqualTo("A");
        assertThat(lookup.require("类型", "其他")).isEqualTo("D");
        for (String raw : List.of("普通", "禁用", "C", "")) {
            assertThatThrownBy(() -> lookup.require("类型", raw)).isInstanceOf(IllegalArgumentException.class);
        }
    }

    private ByteArrayInputStream sample() throws IOException {
        byte[] template = ImportWorkbookSupport.buildTemplate("数据", HEADERS);
        try (var workbook = new XSSFWorkbook(new ByteArrayInputStream(template));
             var out = new ByteArrayOutputStream()) {
            var sheet = workbook.getSheetAt(0);
            var row = sheet.createRow(2);
            row.createCell(0).setCellValue("示例");
            row.createCell(1).setCellValue("2026年1月2日");
            row.createCell(2).setCellValue(7);
            row.createCell(3).setCellValue("是");
            var invalid = sheet.createRow(3);
            invalid.createCell(0).setCellValue("日期错误");
            invalid.createCell(1).setCellValue("2026/2/30");
            sheet.createRow(4).createCell(0).setCellFormula("1+1");
            workbook.write(out);
            return new ByteArrayInputStream(out.toByteArray());
        }
    }
}
