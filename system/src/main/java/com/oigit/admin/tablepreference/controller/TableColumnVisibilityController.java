package com.oigit.admin.tablepreference.controller;

import com.oigit.admin.core.web.R;
import com.oigit.admin.tablepreference.app.TablePreferenceAppService;
import com.oigit.admin.tablepreference.dto.req.TableColumnVisibilityClearReqDTO;
import com.oigit.admin.tablepreference.dto.req.TableColumnVisibilityGetReqDTO;
import com.oigit.admin.tablepreference.dto.rsp.TableColumnVisibilityRspDTO;
import com.oigit.admin.tablepreference.dto.req.TableColumnVisibilitySaveReqDTO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@Tag(name = "表格列显隐", description = "按当前登录用户保存表格列显示与隐藏")
@RequestMapping("/api/system/table-column-visibility")
public class TableColumnVisibilityController {
    private final TablePreferenceAppService appService;

    public TableColumnVisibilityController(TablePreferenceAppService appService) {
        this.appService = appService;
    }

    @Operation(summary = "读取当前用户的表格列显隐", operationId = "getTableColumnVisibility")
    @PostMapping("/get")
    public R<TableColumnVisibilityRspDTO> get(@Valid @RequestBody TableColumnVisibilityGetReqDTO request) {
        return R.ok(appService.getTableColumnVisibility(request.getTableId()));
    }

    @Operation(summary = "保存当前用户的表格列显隐", operationId = "saveTableColumnVisibility")
    @PostMapping("/save")
    public R<TableColumnVisibilityRspDTO> save(@Valid @RequestBody TableColumnVisibilitySaveReqDTO request) {
        return R.ok(appService.save(request));
    }

    @Operation(summary = "清除当前用户的表格列显隐", operationId = "clearTableColumnVisibility")
    @PostMapping("/clear")
    public R<Void> clear(@Valid @RequestBody TableColumnVisibilityClearReqDTO request) {
        appService.clearTableColumnVisibility(request.getTableId());
        return R.ok();
    }
}
