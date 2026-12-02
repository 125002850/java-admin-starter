package com.oigit.admin.dict.domain.service;

import com.oigit.admin.core.dict.GlobalDictItemReferenceChecker;
import com.oigit.admin.core.enums.EnableStatusEnum;
import com.oigit.admin.core.exception.BizException;
import com.oigit.admin.dict.domain.model.GlobalDictItem;
import com.oigit.admin.dict.domain.model.GlobalDictType;
import com.oigit.admin.dict.domain.repository.GlobalDictItemRepository;
import com.oigit.admin.dict.domain.repository.GlobalDictTypeRepository;
import com.oigit.admin.dict.enums.DictErrorCode;
import java.util.List;
import java.util.stream.Collectors;

public class GlobalDictDomainService {

    private final GlobalDictTypeRepository globalDictTypeRepository;
    private final GlobalDictItemRepository globalDictItemRepository;
    private final EnumDictionaryPolicy enumDictionaryPolicy;

    private final List<GlobalDictItemReferenceChecker> referenceCheckers;

    public GlobalDictDomainService(
            GlobalDictTypeRepository globalDictTypeRepository,
            GlobalDictItemRepository globalDictItemRepository,
            EnumDictionaryPolicy enumDictionaryPolicy,
            List<GlobalDictItemReferenceChecker> referenceCheckers
    ) {
        this.globalDictTypeRepository = globalDictTypeRepository;
        this.globalDictItemRepository = globalDictItemRepository;
        this.enumDictionaryPolicy = enumDictionaryPolicy;
        this.referenceCheckers = List.copyOf(referenceCheckers);
    }

    public void createGlobalType(String dictTypeCode, String dictTypeName) {
        if (globalDictTypeRepository.existsByCode(dictTypeCode, null)) {
            throw new BizException(DictErrorCode.GLOBAL_DICT_TYPE_CODE_DUPLICATED);
        }
        GlobalDictType dictType = new GlobalDictType();
        dictType.setDictTypeCode(dictTypeCode);
        dictType.setDictTypeName(dictTypeName);
        globalDictTypeRepository.create(dictType);
    }

    public void updateGlobalType(Long id, String dictTypeCode, String dictTypeName) {
        GlobalDictType dictType = getGlobalType(id);
        if (enumDictionaryPolicy.isEnumDictionary(dictType.getDictTypeCode())
                && !dictType.getDictTypeCode().equals(dictTypeCode)) {
            throw new BizException(DictErrorCode.ENUM_DICT_CONTRACT_PROTECTED);
        }
        if (globalDictTypeRepository.existsByCode(dictTypeCode, id)) {
            throw new BizException(DictErrorCode.GLOBAL_DICT_TYPE_CODE_DUPLICATED);
        }

        String oldTypeCode = dictType.getDictTypeCode();
        boolean codeChanged = !oldTypeCode.equals(dictTypeCode);
        List<GlobalDictItem> items = codeChanged ? globalDictItemRepository.lockByTypeCode(oldTypeCode) : List.of();
        rejectReferencedItems(items);
        dictType.setDictTypeCode(dictTypeCode);
        dictType.setDictTypeName(dictTypeName);
        globalDictTypeRepository.update(dictType);
        if (!items.isEmpty()) {
            globalDictItemRepository.changeTypeCode(items, dictTypeCode);
        }
    }

    public void deleteGlobalType(Long id) {
        GlobalDictType dictType = getGlobalType(id);
        rejectEnumDictionaryMutation(dictType.getDictTypeCode());
        if (!globalDictItemRepository.lockByTypeCode(dictType.getDictTypeCode()).isEmpty()) {
            throw new BizException(DictErrorCode.GLOBAL_DICT_TYPE_HAS_ITEMS);
        }
        globalDictTypeRepository.deleteById(dictType.getId());
    }

    public void createGlobalItem(
            String dictTypeCode,
            String dictItemCode,
            String dictItemName,
            Integer sortOrder,
            String remark,
            EnableStatusEnum status
    ) {
        lockGlobalType(dictTypeCode);
        rejectEnumDictionaryMutation(dictTypeCode);
        if (globalDictItemRepository.existsByTypeAndCode(dictTypeCode, dictItemCode, null)) {
            throw new BizException(DictErrorCode.GLOBAL_DICT_ITEM_CODE_DUPLICATED);
        }

        GlobalDictItem dictItem = new GlobalDictItem();
        dictItem.setDictTypeCode(dictTypeCode);
        dictItem.setDictItemCode(dictItemCode);
        dictItem.setDictItemName(dictItemName);
        dictItem.setSortOrder(sortOrder != null ? sortOrder : 0);
        dictItem.setRemark(remark);
        dictItem.setStatus(status != null ? status : EnableStatusEnum.ENABLE);
        globalDictItemRepository.create(dictItem);
    }

    public void updateGlobalItem(
            Long id,
            String dictTypeCode,
            String dictItemCode,
            String dictItemName,
            Integer sortOrder,
            String remark,
            EnableStatusEnum status
    ) {
        var targetType = globalDictTypeRepository.lockByCode(dictTypeCode);
        GlobalDictItem dictItem = globalDictItemRepository.lockByIds(List.of(id)).stream().findFirst()
                .orElseThrow(() -> new BizException(DictErrorCode.GLOBAL_DICT_ITEM_NOT_FOUND));
        if (targetType.isEmpty()) {
            throw new BizException(DictErrorCode.GLOBAL_DICT_TYPE_NOT_FOUND);
        }
        boolean codeChanged = !dictItem.getDictTypeCode().equals(dictTypeCode)
                || !dictItem.getDictItemCode().equals(dictItemCode);
        if (codeChanged && (enumDictionaryPolicy.isEnumDictionary(dictItem.getDictTypeCode())
                || enumDictionaryPolicy.isEnumDictionary(dictTypeCode))) {
            throw new BizException(DictErrorCode.ENUM_DICT_CONTRACT_PROTECTED);
        }
        if (globalDictItemRepository.existsByTypeAndCode(dictTypeCode, dictItemCode, id)) {
            throw new BizException(DictErrorCode.GLOBAL_DICT_ITEM_CODE_DUPLICATED);
        }

        if (codeChanged || (dictItem.getStatus() == EnableStatusEnum.ENABLE && status == EnableStatusEnum.DISABLE)) {
            rejectReferencedItems(List.of(dictItem));
        }
        dictItem.setDictTypeCode(dictTypeCode);
        dictItem.setDictItemCode(dictItemCode);
        dictItem.setDictItemName(dictItemName);
        dictItem.setSortOrder(sortOrder != null ? sortOrder : dictItem.getSortOrder());
        dictItem.setRemark(remark);
        dictItem.setStatus(status != null ? status : dictItem.getStatus());
        globalDictItemRepository.update(dictItem);
    }

    public void deleteGlobalItems(List<Long> ids) {
        List<GlobalDictItem> items = globalDictItemRepository.lockByIds(ids);
        long expectedSize = ids.stream().distinct().count();
        if (items.size() != expectedSize) {
            throw new BizException(DictErrorCode.GLOBAL_DICT_ITEM_NOT_FOUND);
        }
        if (items.stream().anyMatch(item -> enumDictionaryPolicy.isEnumDictionary(item.getDictTypeCode()))) {
            throw new BizException(DictErrorCode.ENUM_DICT_CONTRACT_PROTECTED);
        }
        rejectReferencedItems(items);
        if (!items.isEmpty()) {
            globalDictItemRepository.deleteByIds(items.stream().map(GlobalDictItem::getId).toList());
        }
    }

    public void requireEnabledItemForReference(String dictTypeCode, String dictItemCode) {
        if (!globalDictItemRepository.lockEnabledItem(dictTypeCode, dictItemCode)) {
            throw new BizException(DictErrorCode.GLOBAL_DICT_ITEM_UNAVAILABLE);
        }
    }

    private void rejectReferencedItems(List<GlobalDictItem> items) {
        if (items.isEmpty() || referenceCheckers.isEmpty()) {
            return;
        }
        var codesByType = items.stream().collect(Collectors.groupingBy(GlobalDictItem::getDictTypeCode,
                Collectors.mapping(GlobalDictItem::getDictItemCode, Collectors.toList())));
        for (var entry : codesByType.entrySet()) {
            for (var checker : referenceCheckers) {
                if (checker.anyReferenced(entry.getKey(), entry.getValue())) {
                    throw new BizException(DictErrorCode.GLOBAL_DICT_ITEM_REFERENCED);
                }
            }
        }
    }

    private GlobalDictType getGlobalType(Long id) {
        return globalDictTypeRepository.lockById(id)
                .orElseThrow(() -> new BizException(DictErrorCode.GLOBAL_DICT_TYPE_NOT_FOUND));
    }

    private void lockGlobalType(String dictTypeCode) {
        globalDictTypeRepository.lockByCode(dictTypeCode)
                .orElseThrow(() -> new BizException(DictErrorCode.GLOBAL_DICT_TYPE_NOT_FOUND));
    }

    private void rejectEnumDictionaryMutation(String dictTypeCode) {
        if (enumDictionaryPolicy.isEnumDictionary(dictTypeCode)) {
            throw new BizException(DictErrorCode.ENUM_DICT_CONTRACT_PROTECTED);
        }
    }
}
