package com.oigit.admin.core.dict;

import java.util.List;

/** Checks business references after the dictionary rows have been locked in the current transaction. */
public interface GlobalDictItemReferenceChecker {

    boolean anyReferenced(String dictTypeCode, List<String> dictItemCodes);
}
