package com.oigit.admin.tablepreference.dto.rsp;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.ArrayList;
import java.util.List;

@Schema(description = "当前用户的表格列排序")
public class TableSortRspDTO {
    @Schema(description = "表格标识", example = "business-info-list")
    private String tableId;
    @Schema(description = "当前用户是否已保存排序。false 表示沿用页面初始排序")
    private boolean saved;
    @Schema(description = "已保存的排序。未保存时为空数组")
    private List<TableSortItemRspDTO> sorting = new ArrayList<>();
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

    public List<TableSortItemRspDTO> getSorting() {
        return sorting;
    }

    public void setSorting(List<TableSortItemRspDTO> sorting) {
        this.sorting = sorting;
    }

    public Integer getVersion() {
        return version;
    }

    public void setVersion(Integer version) {
        this.version = version;
    }
}
