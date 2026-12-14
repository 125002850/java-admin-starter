package com.oigit.admin.tablepreference.dto.rsp;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import io.swagger.v3.oas.annotations.media.Schema;

@JsonIgnoreProperties(ignoreUnknown = true)
@Schema(description = "已保存的单列显隐")
public class TableColumnVisibilityItemRspDTO {
    @Schema(description = "列标识", example = "customerName")
    private String id;
    @Schema(description = "是否显示", example = "true")
    private Boolean visible;

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public Boolean getVisible() {
        return visible;
    }

    public void setVisible(Boolean visible) {
        this.visible = visible;
    }
}
