package com.oigit.admin.tablepreference.domain.model;

public record TablePreference(String contentJson, int schemaVersion, int version) {
    public static final int CURRENT_SCHEMA = 1;
}
