package com.oigit.admin.excel.enums;

import com.oigit.admin.core.exception.ErrorCode;
import com.oigit.admin.core.exception.ErrorCodeDetail;

public enum ExcelImportErrorCode implements ErrorCode {
    INVALID_FILE(3005201, "请上传有效的 XLSX 文件"),
    FILE_TOO_LARGE(3005202, "工作簿超过导入大小限制"),
    INVALID_HEADER(3005203, "导入表头不正确"),
    ROW_LIMIT(3005204, "导入行数超限"),
    EMPTY(3005205, "没有可导入的数据行"),
    TEMPLATE_FAILED(3005206, "生成导入模板失败");

    private final int code;
    private final String msg;

    ExcelImportErrorCode(int code, String msg) {
        this.code = code;
        this.msg = msg;
    }

    @Override
    public int getCode() {
        return code;
    }

    @Override
    public String getMsg() {
        return msg;
    }

    public static ErrorCode invalidHeader(String reason) {
        return new ErrorCodeDetail(INVALID_HEADER, reason);
    }

    public static ErrorCode rowLimit(int maxRows) {
        return new ErrorCodeDetail(ROW_LIMIT, "单次最多导入 " + maxRows + " 行");
    }
}
