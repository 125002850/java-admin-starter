package com.oigit.admin.tablepreference.app;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.oigit.admin.core.exception.BizException;
import com.oigit.admin.core.exception.CommonErrorCode;
import com.oigit.admin.core.operator.OperatorContext;
import com.oigit.admin.tablepreference.domain.model.TablePreference;
import com.oigit.admin.tablepreference.domain.repository.TablePreferenceRepository;
import com.oigit.admin.tablepreference.dto.req.*;
import com.oigit.admin.tablepreference.dto.rsp.*;
import com.oigit.admin.tablepreference.enums.TableSortErrorCode;
import jakarta.validation.Validator;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;
import java.util.function.Function;

@Service
public class TablePreferenceAppService {
    private static final String SORT = "sort";
    private static final String ORDER = "order";
    private static final String VISIBILITY = "visibility";

    private final TablePreferenceRepository repository;
    private final ObjectMapper mapper;
    private final Validator validator;

    public TablePreferenceAppService(TablePreferenceRepository repository, ObjectMapper mapper, Validator validator) {
        this.repository = repository;
        this.mapper = mapper;
        this.validator = validator;
    }

    public TableSortRspDTO getTableSort(String tableId) {
        var response = new TableSortRspDTO();
        response.setTableId(tableId);
        var stored = repository.find(currentUser(SORT), tableId, SORT).orElse(null);
        var request = read(stored, TableSortSaveReqDTO.class, r -> r.getSorting().stream().map(TableSortItemReqDTO::getId).toList());
        if (request != null && tableId.equals(request.getTableId())) {
            fill(response, request, stored.version());
        }
        return response;
    }

    @Transactional
    public TableSortRspDTO save(TableSortSaveReqDTO request) {
        int version = save(SORT, request.getTableId(), request,
                r -> r.getSorting().stream().map(TableSortItemReqDTO::getId).toList(), TableSortErrorCode.SORTING_DUPLICATED);
        var response = new TableSortRspDTO();
        response.setTableId(request.getTableId());
        fill(response, request, version);
        return response;
    }

    @Transactional
    public void clearTableSort(String tableId) {
        repository.clear(currentUser(SORT), tableId, SORT);
    }

    private void fill(TableSortRspDTO response, TableSortSaveReqDTO request, int version) {
        response.setSaved(true);
        response.setVersion(version);
        response.setSorting(request.getSorting().stream().map(item -> {
            var result = new TableSortItemRspDTO();
            result.setId(item.getId());
            result.setDesc(item.getDesc());
            return result;
        }).toList());
    }

    public TableColumnOrderRspDTO getTableColumnOrder(String tableId) {
        var response = new TableColumnOrderRspDTO();
        response.setTableId(tableId);
        var stored = repository.find(currentUser(ORDER), tableId, ORDER).orElse(null);
        var request = read(stored, TableColumnOrderSaveReqDTO.class, TableColumnOrderSaveReqDTO::getColumnOrder);
        if (request != null && tableId.equals(request.getTableId())) {
            fill(response, request, stored.version());
        }
        return response;
    }

    @Transactional
    public TableColumnOrderRspDTO save(TableColumnOrderSaveReqDTO request) {
        int version = save(ORDER, request.getTableId(), request,
                TableColumnOrderSaveReqDTO::getColumnOrder, TableSortErrorCode.COLUMN_ORDER_DUPLICATED);
        var response = new TableColumnOrderRspDTO();
        response.setTableId(request.getTableId());
        fill(response, request, version);
        return response;
    }

    @Transactional
    public void clearTableColumnOrder(String tableId) {
        repository.clear(currentUser(ORDER), tableId, ORDER);
    }

    private void fill(TableColumnOrderRspDTO response, TableColumnOrderSaveReqDTO request, int version) {
        response.setSaved(true);
        response.setVersion(version);
        response.setLayoutVersion(request.getLayoutVersion());
        response.setColumnOrder(request.getColumnOrder());
    }

    public TableColumnVisibilityRspDTO getTableColumnVisibility(String tableId) {
        var response = new TableColumnVisibilityRspDTO();
        response.setTableId(tableId);
        var stored = repository.find(currentUser(VISIBILITY), tableId, VISIBILITY).orElse(null);
        var request = read(stored, TableColumnVisibilitySaveReqDTO.class, r -> r.getVisibility().stream().map(TableColumnVisibilityItemReqDTO::getId).toList());
        if (request != null && tableId.equals(request.getTableId())) {
            fill(response, request, stored.version());
        }
        return response;
    }

    @Transactional
    public TableColumnVisibilityRspDTO save(TableColumnVisibilitySaveReqDTO request) {
        int version = save(VISIBILITY, request.getTableId(), request,
                r -> r.getVisibility().stream().map(TableColumnVisibilityItemReqDTO::getId).toList(), TableSortErrorCode.COLUMN_VISIBILITY_DUPLICATED);
        var response = new TableColumnVisibilityRspDTO();
        response.setTableId(request.getTableId());
        fill(response, request, version);
        return response;
    }

    @Transactional
    public void clearTableColumnVisibility(String tableId) {
        repository.clear(currentUser(VISIBILITY), tableId, VISIBILITY);
    }

    private void fill(TableColumnVisibilityRspDTO response, TableColumnVisibilitySaveReqDTO request, int version) {
        response.setSaved(true);
        response.setVersion(version);
        response.setLayoutVersion(request.getLayoutVersion());
        response.setVisibility(request.getVisibility().stream().map(item -> {
            var result = new TableColumnVisibilityItemRspDTO();
            result.setId(item.getId());
            result.setVisible(item.getVisible());
            return result;
        }).toList());
    }

    private <T> int save(String type, String tableId, T request, Function<T, List<String>> columns,
                         TableSortErrorCode duplicate) {
        long userId = currentUser(type);
        if (!validator.validate(request).isEmpty()) {
            throw new BizException(CommonErrorCode.PARAM_ERROR);
        }
        if (hasDuplicates(columns.apply(request))) {
            throw new BizException(duplicate);
        }
        try {
            return repository.save(userId, tableId, type, mapper.writeValueAsString(request));
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("表格偏好序列化失败", ex);
        }
    }

    // 回读时沿用写入约束，旧版本或损坏内容按未配置处理，允许用户重新保存。
    private <T> T read(TablePreference stored, Class<T> type, Function<T, List<String>> columns) {
        if (stored == null || stored.schemaVersion() != TablePreference.CURRENT_SCHEMA) {
            return null;
        }
        try {
            T value = mapper.readValue(stored.contentJson(), type);
            return value == null || !validator.validate(value).isEmpty() || hasDuplicates(columns.apply(value))
                    ? null : value;
        } catch (JsonProcessingException ex) {
            return null;
        }
    }

    private static boolean hasDuplicates(List<String> columns) {
        return new HashSet<>(columns).size() != columns.size();
    }

    private static long currentUser(String type) {
        Long userId = OperatorContext.getOperatorId();
        if (userId == null || userId <= 0) {
            throw new BizException(VISIBILITY.equals(type)
                    ? TableSortErrorCode.COLUMN_VISIBILITY_USER_REQUIRED : TableSortErrorCode.USER_REQUIRED);
        }
        return userId;
    }
}
