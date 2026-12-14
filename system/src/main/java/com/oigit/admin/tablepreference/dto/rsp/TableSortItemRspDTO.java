package com.oigit.admin.tablepreference.dto.rsp;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import io.swagger.v3.oas.annotations.media.Schema;

@JsonIgnoreProperties(ignoreUnknown = true)
@Schema(description = "已保存的单列排序")
public class TableSortItemRspDTO {
    @Schema(description = "列标识", example = "customerName")
    private String id;
    @Schema(description = "是否降序", example = "false")
    private Boolean desc;

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public Boolean getDesc() {
        return desc;
    }

    public void setDesc(Boolean desc) {
        this.desc = desc;
    }
}
