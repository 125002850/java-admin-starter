package com.oigit.admin.file.dto.rsp;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "打包下载响应")
public class ArchiveDownloadRspDTO {

    @Schema(description = "压缩包文件名", example = "附件打包.zip")
    private String fileName;

    @Schema(description = "压缩包对象键", example = "file/archive/2026/11/26/example.zip")
    private String objectKey;

    @Schema(description = "临时下载地址", example = "/local-files/file/archive/2026/11/26/example.zip")
    private String downloadUrl;

    @Schema(description = "内容类型", example = "application/zip")
    private String contentType;

    @Schema(description = "压缩包大小，单位字节", example = "2048")
    private Long fileSize;

    public ArchiveDownloadRspDTO() {
    }

    public ArchiveDownloadRspDTO(
            String fileName,
            String objectKey,
            String downloadUrl,
            String contentType,
            Long fileSize
    ) {
        this.fileName = fileName;
        this.objectKey = objectKey;
        this.downloadUrl = downloadUrl;
        this.contentType = contentType;
        this.fileSize = fileSize;
    }

    public String getFileName() {
        return fileName;
    }

    public void setFileName(String fileName) {
        this.fileName = fileName;
    }

    public String getObjectKey() {
        return objectKey;
    }

    public void setObjectKey(String objectKey) {
        this.objectKey = objectKey;
    }

    public String getDownloadUrl() {
        return downloadUrl;
    }

    public void setDownloadUrl(String downloadUrl) {
        this.downloadUrl = downloadUrl;
    }

    public String getContentType() {
        return contentType;
    }

    public void setContentType(String contentType) {
        this.contentType = contentType;
    }

    public Long getFileSize() {
        return fileSize;
    }

    public void setFileSize(Long fileSize) {
        this.fileSize = fileSize;
    }
}
