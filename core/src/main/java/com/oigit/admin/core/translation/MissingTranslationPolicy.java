package com.oigit.admin.core.translation;

public enum MissingTranslationPolicy {
    NULL,
    SOURCE,
    /** 未命中时保留目标字段已有值。 */
    KEEP
}
