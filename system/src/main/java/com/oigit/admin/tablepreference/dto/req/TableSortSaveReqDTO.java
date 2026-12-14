package com.oigit.admin.tablepreference.dto.req;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;

@Schema(description = "保存当前用户的表格列排序")
public class TableSortSaveReqDTO {
    @NotBlank
    @Size(max = 128)
    @Pattern(regexp = "\\S{1,128}")
    @Schema(description = "表格标识", example = "business-info-list", requiredMode = Schema.RequiredMode.REQUIRED)
    private String tableId;

    @NotNull
    @Size(max = 20)
    @Valid
    @Schema(description = "排序列，按优先级从高到低。空数组表示显式不排序", requiredMode = Schema.RequiredMode.REQUIRED)
    private List<@NotNull TableSortItemReqDTO> sorting;

    public String getTableId() {
        return tableId;
    }

    public void setTableId(String tableId) {
        this.tableId = tableId;
    }

    public List<@NotNull TableSortItemReqDTO> getSorting() {
        return sorting;
    }

    public void setSorting(List<@NotNull TableSortItemReqDTO> sorting) {
        this.sorting = sorting;
    }
}
