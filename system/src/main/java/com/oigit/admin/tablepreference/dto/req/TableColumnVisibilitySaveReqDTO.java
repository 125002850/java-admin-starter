package com.oigit.admin.tablepreference.dto.req;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;

@Schema(description = "保存当前用户的表格列显隐")
public class TableColumnVisibilitySaveReqDTO {
    @NotBlank
    @Size(max = 128)
    @Pattern(regexp = "\\S{1,128}")
    @Schema(description = "表格标识", example = "business-info-list", requiredMode = Schema.RequiredMode.REQUIRED)
    private String tableId;

    @NotNull
    @Valid
    @Size(max = 300)
    @Schema(description = "列显隐配置", requiredMode = Schema.RequiredMode.REQUIRED)
    private List<@NotNull TableColumnVisibilityItemReqDTO> visibility;

    @NotNull
    @Min(0)
    @Max(100000)
    @Schema(description = "列布局版本。与页面 columnOrderVersion 不一致时，前端忽略这份显隐配置",
            example = "1", requiredMode = Schema.RequiredMode.REQUIRED)
    private Integer layoutVersion;

    public String getTableId() {
        return tableId;
    }

    public void setTableId(String tableId) {
        this.tableId = tableId;
    }

    public List<@NotNull TableColumnVisibilityItemReqDTO> getVisibility() {
        return visibility;
    }

    public void setVisibility(List<@NotNull TableColumnVisibilityItemReqDTO> visibility) {
        this.visibility = visibility;
    }

    public Integer getLayoutVersion() {
        return layoutVersion;
    }

    public void setLayoutVersion(Integer layoutVersion) {
        this.layoutVersion = layoutVersion;
    }
}
