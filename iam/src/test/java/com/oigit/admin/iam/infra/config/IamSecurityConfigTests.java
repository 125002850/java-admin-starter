package com.oigit.admin.iam.infra.config;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import static org.assertj.core.api.Assertions.assertThat;

class IamSecurityConfigTests {
    @Test
    void onlyDevAloneCanDisablePasswordChange() {
        var config = new IamSecurityConfig();
        var properties = new IamProperties();
        var environment = new MockEnvironment();
        properties.setEnforcePasswordChange(false);
        assertThat(config.authenticationOptions(properties, environment).enforcePasswordChange()).isTrue();

        environment.setActiveProfiles("prod");
        assertThat(config.authenticationOptions(properties, environment).enforcePasswordChange()).isTrue();
        environment.setActiveProfiles("dev", "staging");
        assertThat(config.authenticationOptions(properties, environment).enforcePasswordChange()).isTrue();

        environment.setActiveProfiles("dev");
        assertThat(config.authenticationOptions(properties, environment).enforcePasswordChange()).isFalse();
        properties.setEnforcePasswordChange(true);
        assertThat(config.authenticationOptions(properties, environment).enforcePasswordChange()).isTrue();
    }
}
