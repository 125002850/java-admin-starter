package com.oigit.admin.iam.app;

import com.oigit.admin.iam.domain.model.PermissionSnapshot;

/** 应用层认证参数，由配置装配层提供。 */
public record AuthenticationOptions(
        long refreshTokenTtlDays, long failureDelayMillis, boolean enforcePasswordChange) {

    public boolean requiresPasswordChange(PermissionSnapshot snapshot) {
        return enforcePasswordChange && snapshot.isMustChangePassword();
    }
}
