package com.oigit.admin.excel.app;

import com.oigit.admin.core.exception.BizException;
import com.oigit.admin.excel.enums.ExcelImportErrorCode;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.zip.ZipInputStream;

/** 小批量 XLSX 导入。解析器只转换和校验行，业务写入应在整个文件通过格式与限额检查后执行。 */
public final class ImportWorkbookSupport {
    private static final int MAX_FILE_BYTES = 5 * 1024 * 1024;
    private static final int MAX_EXPANDED_BYTES = 16 * 1024 * 1024;

    private ImportWorkbookSupport() {}

    public record Failure(int rowNumber, String reason) {}
    public record ParsedRow<T>(int rowNumber, T value) {}
    public record Result<T>(List<ParsedRow<T>> rows, List<Failure> failures) {
        public int total() {
            return rows.size() + failures.size();
        }
    }

    public static byte[] buildTemplate(String sheetName, List<String> headers) {
        try (var workbook = new XSSFWorkbook(); var out = new ByteArrayOutputStream()) {
            var sheet = workbook.createSheet(sheetName);
            var row = sheet.createRow(0);
            for (int index = 0; index < headers.size(); index++) {
                row.createCell(index).setCellValue(headers.get(index));
                sheet.setColumnWidth(index, 18 * 256);
            }
            workbook.write(out);
            return out.toByteArray();
        } catch (IOException ex) {
            throw new BizException(ExcelImportErrorCode.TEMPLATE_FAILED);
        }
    }

    public static <T> Result<T> parseRows(InputStream input, List<String> headers, int maxRows,
                                           Function<Cells, T> parser) {
        if (maxRows <= 0 || headers.isEmpty()) {
            throw new IllegalArgumentException("导入行数上限和表头必须有效");
        }
        try (var workbook = open(input)) {
            if (workbook.getNumberOfSheets() == 0) {
                throw new BizException(ExcelImportErrorCode.EMPTY);
            }
            var sheet = workbook.getSheetAt(0);
            var formatter = new DataFormatter(Locale.CHINA);
            var columns = readHeader(sheet.getRow(0), headers, formatter);
            List<ParsedRow<T>> rows = new ArrayList<>();
            List<Failure> failures = new ArrayList<>();
            for (Row row : sheet) {
                if (row.getRowNum() == 0 || columns.values().stream()
                        .allMatch(i -> formatter.formatCellValue(row.getCell(i)).isBlank())) {
                    continue;
                }
                if (rows.size() + failures.size() >= maxRows) {
                    throw new BizException(ExcelImportErrorCode.rowLimit(maxRows));
                }
                int number = row.getRowNum() + 1;
                try {
                    rows.add(new ParsedRow<>(number, parser.apply(new Cells(row, columns, formatter))));
                } catch (IllegalArgumentException ex) {
                    failures.add(new Failure(number, ex.getMessage()));
                }
            }
            if (rows.isEmpty() && failures.isEmpty()) {
                throw new BizException(ExcelImportErrorCode.EMPTY);
            }
            return new Result<>(List.copyOf(rows), List.copyOf(failures));
        } catch (IOException ex) {
            throw new BizException(ExcelImportErrorCode.INVALID_FILE);
        }
    }

    private static XSSFWorkbook open(InputStream input) {
        if (input == null) {
            throw new BizException(ExcelImportErrorCode.INVALID_FILE);
        }
        try {
            byte[] bytes = input.readNBytes(MAX_FILE_BYTES + 1);
            if (bytes.length > MAX_FILE_BYTES) {
                throw new BizException(ExcelImportErrorCode.FILE_TOO_LARGE);
            }
            // POI 构建完整工作簿前限制所有条目的实际解压总量，不信任上传方声明的大小。
            try (var zip = new ZipInputStream(new ByteArrayInputStream(bytes))) {
                byte[] buffer = new byte[8192];
                int remaining = MAX_EXPANDED_BYTES;
                while (zip.getNextEntry() != null) {
                    int count;
                    while ((count = zip.read(buffer)) != -1) {
                        remaining -= count;
                        if (remaining < 0) {
                            throw new BizException(ExcelImportErrorCode.FILE_TOO_LARGE);
                        }
                    }
                }
            }
            return new XSSFWorkbook(new ByteArrayInputStream(bytes));
        } catch (BizException ex) {
            throw ex;
        } catch (IOException | RuntimeException ex) {
            throw new BizException(ExcelImportErrorCode.INVALID_FILE);
        }
    }

    private static Map<String, Integer> readHeader(Row row, List<String> headers, DataFormatter formatter) {
        Map<String, Integer> columns = new HashMap<>();
        if (row != null) {
            for (Cell cell : row) {
                String name = formatter.formatCellValue(cell).strip();
                if (!name.isEmpty() && columns.putIfAbsent(name, cell.getColumnIndex()) != null) {
                    throw new BizException(ExcelImportErrorCode.invalidHeader("表头重复：" + name));
                }
            }
        }
        for (String header : headers) {
            if (!columns.containsKey(header)) {
                throw new BizException(ExcelImportErrorCode.invalidHeader("缺少表头列：" + header));
            }
        }
        return columns;
    }

    public static final class Cells {
        private static final List<DateTimeFormatter> DATES = List.of(
                DateTimeFormatter.ISO_LOCAL_DATE,
                DateTimeFormatter.ofPattern("uuuu/M/d").withResolverStyle(ResolverStyle.STRICT),
                DateTimeFormatter.ofPattern("uuuu年M月d日").withResolverStyle(ResolverStyle.STRICT));

        private final Row row;
        private final Map<String, Integer> columns;
        private final DataFormatter formatter;

        private Cells(Row row, Map<String, Integer> columns, DataFormatter formatter) {
            this.row = row;
            this.columns = columns;
            this.formatter = formatter;
        }

        private Cell cell(String column) {
            Integer index = columns.get(column);
            Cell cell = index == null ? null : row.getCell(index);
            if (cell != null && (cell.getCellType() == CellType.FORMULA || cell.getCellType() == CellType.ERROR)) {
                throw new IllegalArgumentException(column + "不能使用公式或错误值");
            }
            return cell;
        }

        public String optionalText(String column) {
            String value = formatter.formatCellValue(cell(column)).strip();
            return value.isEmpty() ? null : value;
        }

        public String requiredText(String column) {
            String value = optionalText(column);
            if (value == null) {
                throw new IllegalArgumentException(column + "不能为空");
            }
            return value;
        }

        public Integer optionalInteger(String column) {
            String value = optionalText(column);
            try {
                return value == null ? null : Integer.valueOf(value);
            } catch (NumberFormatException ex) {
                throw new IllegalArgumentException(column + "须为整数");
            }
        }

        public Boolean optionalBoolean(String column) {
            String value = optionalText(column);
            if (value == null) {
                return null;
            }
            return switch (value.toLowerCase(Locale.ROOT)) {
                case "是", "true", "y", "yes", "1" -> true;
                case "否", "false", "n", "no", "0" -> false;
                default -> throw new IllegalArgumentException(column + "请填写是或否");
            };
        }

        public LocalDate optionalDate(String column) {
            Cell cell = cell(column);
            if (cell != null && cell.getCellType() == CellType.NUMERIC && DateUtil.isCellDateFormatted(cell)) {
                return cell.getLocalDateTimeCellValue().toLocalDate();
            }
            String value = optionalText(column);
            if (value == null) {
                return null;
            }
            for (var format : DATES) {
                try {
                    return LocalDate.parse(value, format);
                } catch (DateTimeParseException ignored) {
                    // 尝试下一种已支持的日期格式。
                }
            }
            throw new IllegalArgumentException(column + "日期格式无效，请使用 yyyy-MM-dd");
        }
    }
}
