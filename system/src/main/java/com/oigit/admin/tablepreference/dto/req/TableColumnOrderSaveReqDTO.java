package com.oigit.admin.tablepreference.dto.req;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;

@Schema(description = "保存当前用户的表格列顺序")
public class TableColumnOrderSaveReqDTO {
    @NotBlank
    @Size(max = 128)
    @Pattern(regexp = "\\S{1,128}")
    @Schema(description = "表格标识", example = "business-info-list", requiredMode = Schema.RequiredMode.REQUIRED)
    private String tableId;

    @NotNull
    @Size(max = 300)
    @Schema(description = "从左到右的列标识", requiredMode = Schema.RequiredMode.REQUIRED)
    private List<@NotBlank @Size(max = 128) @Pattern(regexp = "\\S{1,128}") String> columnOrder;

    @NotNull
    @Min(0)
    @Max(100000)
    @Schema(description = "列布局版本。与页面 columnOrderVersion 不一致时，前端忽略这份顺序",
            example = "1", requiredMode = Schema.RequiredMode.REQUIRED)
    private Integer layoutVersion;

    public String getTableId() {
        return tableId;
    }

    public void setTableId(String tableId) {
        this.tableId = tableId;
    }

    public List<String> getColumnOrder() {
        return columnOrder;
    }

    public void setColumnOrder(List<String> columnOrder) {
        this.columnOrder = columnOrder;
    }

    public Integer getLayoutVersion() {
        return layoutVersion;
    }

    public void setLayoutVersion(Integer layoutVersion) {
        this.layoutVersion = layoutVersion;
    }
}
