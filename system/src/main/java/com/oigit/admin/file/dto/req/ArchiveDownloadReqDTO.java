package com.oigit.admin.file.dto.req;

import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@Schema(description = "打包下载多个已存储文件的请求")
public class ArchiveDownloadReqDTO {

    @NotEmpty(message = "打包文件不能为空")
    @Size(max = 50, message = "打包文件数量不能超过50个")
    @Valid
    @Schema(description = "待打包文件，按列表顺序写入压缩包，最多 50 个")
    private List<@NotNull(message = "打包文件不能为空") ArchiveDownloadFileReqDTO> files;

    @Size(max = 200, message = "压缩包文件名长度不能超过200")
    @Schema(
            description = "压缩包文件名。不传时由服务端生成；不以 .zip 结尾时自动补上。不能包含路径分隔符",
            example = "附件打包.zip",
            requiredMode = Schema.RequiredMode.NOT_REQUIRED
    )
    private String fileName;

    public List<ArchiveDownloadFileReqDTO> getFiles() {
        return files;
    }

    public void setFiles(List<ArchiveDownloadFileReqDTO> files) {
        this.files = files;
    }

    public String getFileName() {
        return fileName;
    }

    public void setFileName(String fileName) {
        this.fileName = fileName;
    }
}
