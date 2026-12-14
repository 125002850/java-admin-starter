package com.oigit.admin.excel.app;

import com.oigit.admin.dict.dto.rsp.DictOptionRspDTO;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** 每种字典只构建一次，复用 DictAppService.listGlobalOptions 的批量结果。 */
public final class ImportDictLookup {
    private final Map<String, String> codes = new HashMap<>();
    private final Map<String, String> names = new HashMap<>();

    public ImportDictLookup(List<DictOptionRspDTO> options) {
        for (var option : options) {
            if ("enable".equals(option.getStatus())) {
                String code = option.getCode();
                codes.merge(code.toUpperCase(Locale.ROOT), code, ImportDictLookup::unique);
                names.merge(option.getName(), code, ImportDictLookup::unique);
            }
        }
    }

    private static String unique(String oldCode, String code) {
        return oldCode.equals(code) ? code : "";
    }

    public String require(String column, String raw) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException(column + "不能为空");
        }
        String value = raw.strip();
        String code = codes.getOrDefault(value.toUpperCase(Locale.ROOT), names.get(value));
        if (code == null || code.isBlank()) {
            throw new IllegalArgumentException(column + "无法唯一匹配启用的字典项，请检查编码");
        }
        return code;
    }
}
