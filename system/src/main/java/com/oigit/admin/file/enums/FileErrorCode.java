package com.oigit.admin.file.enums;

import com.oigit.admin.core.exception.ErrorCode;

public enum FileErrorCode implements ErrorCode {

    EMPTY_FILE(3002001, "上传文件不能为空"),
    INVALID_BIZ_PATH(3002002, "业务路径格式非法"),
    INVALID_OBJECT_KEY(3002003, "对象键格式非法"),
    FILE_NOT_FOUND(3002004, "文件不存在"),
    FILE_UPLOAD_FAILED(3002005, "文件上传失败"),
    FILE_DELETE_FAILED(3002006, "文件删除失败"),
    TEMP_URL_GENERATE_FAILED(3002007, "临时访问地址生成失败"),
    DIRECT_UPLOAD_NOT_SUPPORTED(3002008, "当前存储类型不支持直传凭证"),
    INVALID_STORAGE_CONFIG(3002009, "文件存储配置非法"),
    DIRECT_UPLOAD_CREDENTIAL_GENERATE_FAILED(3002010, "直传凭证生成失败"),
    FILE_DOWNLOAD_FAILED(3002011, "文件下载失败"),
    ARCHIVE_FILES_EMPTY(3002012, "打包文件不能为空"),
    ARCHIVE_FILE_COUNT_EXCEEDED(3002013, "打包文件数量不能超过50个"),
    ARCHIVE_SIZE_EXCEEDED(3002014, "打包文件总大小不能超过200MB"),
    INVALID_ARCHIVE_ENTRY_NAME(3002015, "压缩包内文件名非法"),
    INVALID_ARCHIVE_FILE_NAME(3002016, "压缩包文件名非法"),
    ARCHIVE_FAILED(3002017, "文件打包失败"),
    UPLOAD_TRANSACTION_REQUIRED(3002018, "附件上传需要活动事务");

    public static ErrorCode unknownQiniuRegion(String region) {
        return new com.oigit.admin.core.exception.ErrorCodeDetail(INVALID_STORAGE_CONFIG, "未知七牛区域: " + region);
    }

    private final int code;
    private final String msg;

    FileErrorCode(int code, String msg) {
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
