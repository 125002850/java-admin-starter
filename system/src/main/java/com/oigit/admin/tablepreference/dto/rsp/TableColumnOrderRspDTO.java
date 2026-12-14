package com.oigit.admin.tablepreference.dto.rsp;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.ArrayList;
import java.util.List;

@Schema(description = "当前用户的表格列顺序")
public class TableColumnOrderRspDTO {
    @Schema(description = "表格标识", example = "business-info-list")
    private String tableId;
    @Schema(description = "当前用户是否已保存列顺序。false 表示沿用页面默认排列")
    private boolean saved;
    @Schema(description = "从左到右的列标识。未保存时为空数组")
    private List<String> columnOrder = new ArrayList<>();
    @Schema(description = "列布局版本。未保存时为空", nullable = true)
    private Integer layoutVersion;
    @Schema(description = "记录版本。未保存时为空", nullable = true)
    private Integer version;

    public String getTableId() {
        return tableId;
    }

    public void setTableId(String tableId) {
        this.tableId = tableId;
    }

    public boolean isSaved() {
        return saved;
    }

    public void setSaved(boolean saved) {
        this.saved = saved;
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

    public Integer getVersion() {
        return version;
    }

    public void setVersion(Integer version) {
        this.version = version;
    }
}
