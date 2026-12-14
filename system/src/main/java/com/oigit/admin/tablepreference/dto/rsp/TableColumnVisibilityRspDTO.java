package com.oigit.admin.tablepreference.dto.rsp;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.ArrayList;
import java.util.List;

@Schema(description = "当前用户的表格列显隐")
public class TableColumnVisibilityRspDTO {
    @Schema(description = "表格标识", example = "business-info-list")
    private String tableId;
    @Schema(description = "当前用户是否已保存列显隐。false 表示沿用页面默认配置")
    private boolean saved;
    @Schema(description = "列显隐配置。未保存时为空数组")
    private List<TableColumnVisibilityItemRspDTO> visibility = new ArrayList<>();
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

    public List<TableColumnVisibilityItemRspDTO> getVisibility() {
        return visibility;
    }

    public void setVisibility(List<TableColumnVisibilityItemRspDTO> visibility) {
        this.visibility = visibility;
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
