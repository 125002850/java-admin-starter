package com.oigit.admin.tablepreference.controller;

import com.oigit.admin.core.web.R;
import com.oigit.admin.tablepreference.app.TablePreferenceAppService;
import com.oigit.admin.tablepreference.dto.req.TableSortClearReqDTO;
import com.oigit.admin.tablepreference.dto.req.TableSortGetReqDTO;
import com.oigit.admin.tablepreference.dto.rsp.TableSortRspDTO;
import com.oigit.admin.tablepreference.dto.req.TableSortSaveReqDTO;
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
@Tag(name = "表格列排序", description = "按当前登录用户保存表格列排序")
@RequestMapping("/api/system/table-sort")
public class TableSortController {
    private final TablePreferenceAppService appService;

    public TableSortController(TablePreferenceAppService appService) {
        this.appService = appService;
    }

    @Operation(summary = "读取当前用户的表格列排序", operationId = "getTableSort")
    @PostMapping("/get")
    public R<TableSortRspDTO> get(@Valid @RequestBody TableSortGetReqDTO request) {
        return R.ok(appService.getTableSort(request.getTableId()));
    }

    @Operation(summary = "保存当前用户的表格列排序", operationId = "saveTableSort")
    @PostMapping("/save")
    public R<TableSortRspDTO> save(@Valid @RequestBody TableSortSaveReqDTO request) {
        return R.ok(appService.save(request));
    }

    @Operation(summary = "清除当前用户的表格列排序", operationId = "clearTableSort")
    @PostMapping("/clear")
    public R<Void> clear(@Valid @RequestBody TableSortClearReqDTO request) {
        appService.clearTableSort(request.getTableId());
        return R.ok();
    }
}
