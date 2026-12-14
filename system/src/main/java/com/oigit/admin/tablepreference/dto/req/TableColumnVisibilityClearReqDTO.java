package com.oigit.admin.tablepreference.dto.req;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

@Schema(description = "清除当前用户的表格列显隐，恢复页面默认配置")
public class TableColumnVisibilityClearReqDTO {
    @NotBlank
    @Size(max = 128)
    @Pattern(regexp = "\\S{1,128}")
    @Schema(description = "表格标识", example = "business-info-list", requiredMode = Schema.RequiredMode.REQUIRED)
    private String tableId;

    public String getTableId() {
        return tableId;
    }

    public void setTableId(String tableId) {
        this.tableId = tableId;
    }
}
