package com.oigit.admin.tablepreference.controller;

import com.oigit.admin.core.web.R;
import com.oigit.admin.tablepreference.app.TablePreferenceAppService;
import com.oigit.admin.tablepreference.dto.req.TableColumnOrderClearReqDTO;
import com.oigit.admin.tablepreference.dto.req.TableColumnOrderGetReqDTO;
import com.oigit.admin.tablepreference.dto.rsp.TableColumnOrderRspDTO;
import com.oigit.admin.tablepreference.dto.req.TableColumnOrderSaveReqDTO;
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
@Tag(name = "表格列顺序", description = "按当前登录用户保存表格字段从左到右的排列顺序")
@RequestMapping("/api/system/table-column-order")
public class TableColumnOrderController {
    private final TablePreferenceAppService appService;

    public TableColumnOrderController(TablePreferenceAppService appService) {
        this.appService = appService;
    }

    @Operation(summary = "读取当前用户的表格列顺序", operationId = "getTableColumnOrder")
    @PostMapping("/get")
    public R<TableColumnOrderRspDTO> get(@Valid @RequestBody TableColumnOrderGetReqDTO request) {
        return R.ok(appService.getTableColumnOrder(request.getTableId()));
    }

    @Operation(summary = "保存当前用户的表格列顺序", operationId = "saveTableColumnOrder")
    @PostMapping("/save")
    public R<TableColumnOrderRspDTO> save(@Valid @RequestBody TableColumnOrderSaveReqDTO request) {
        return R.ok(appService.save(request));
    }

    @Operation(summary = "清除当前用户的表格列顺序", operationId = "clearTableColumnOrder")
    @PostMapping("/clear")
    public R<Void> clear(@Valid @RequestBody TableColumnOrderClearReqDTO request) {
        appService.clearTableColumnOrder(request.getTableId());
        return R.ok();
    }
}
