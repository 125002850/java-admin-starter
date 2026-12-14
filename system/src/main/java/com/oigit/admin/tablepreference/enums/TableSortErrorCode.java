package com.oigit.admin.tablepreference.enums;

import com.oigit.admin.core.exception.ErrorCode;

public enum TableSortErrorCode implements ErrorCode {
    USER_REQUIRED(3005101, "当前用户信息缺失，无法同步表格排序"),
    SORTING_DUPLICATED(3005102, "表格排序包含重复列"),
    COLUMN_ORDER_DUPLICATED(3005103, "表格列顺序包含重复列"),
    COLUMN_VISIBILITY_USER_REQUIRED(3005104, "当前用户信息缺失，无法同步表格列显隐"),
    COLUMN_VISIBILITY_DUPLICATED(3005105, "表格列显隐包含重复列");

    private final int code;
    private final String msg;

    TableSortErrorCode(int code, String msg) {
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
}
