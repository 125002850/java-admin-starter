package com.oigit.admin.file.dto.req;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "待打包文件")
public class ArchiveDownloadFileReqDTO {

    @NotBlank(message = "对象键不能为空")
    @Schema(description = "已存储文件的对象键", example = "attachment/example/2026/05/19/contract.pdf")
    private String objectKey;

    @Size(max = 200, message = "压缩包内文件名长度不能超过200")
    @Schema(
            description = "压缩包内的相对路径或文件名。不传时使用对象键最后一段；可用斜杠表示目录，不能包含 ..",
            example = "合同/采购合同.pdf",
            requiredMode = Schema.RequiredMode.NOT_REQUIRED
    )
    private String entryName;

    public String getObjectKey() {
        return objectKey;
    }

    public void setObjectKey(String objectKey) {
        this.objectKey = objectKey;
    }

    public String getEntryName() {
        return entryName;
    }

    public void setEntryName(String entryName) {
        this.entryName = entryName;
    }
}
