package org.bahmni.module.admin.config.service.impl;

import org.bahmni.module.admin.BaseIntegrationTest;
import org.bahmni.module.admin.config.model.BahmniConfig;
import org.bahmni.module.admin.config.service.BahmniConfigService;
import org.bahmni.module.bahmnicore.LowPrivilegeUser;
import org.junit.Before;
import org.junit.Test;
import org.openmrs.api.APIAuthenticationException;
import org.springframework.beans.factory.annotation.Autowired;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.fail;

/**
 * bahmni-core-014a: any logged-in account could create or overwrite application configuration.
 */
public class BahmniConfigServiceAuthorizationIT extends BaseIntegrationTest {

    @Autowired
    private BahmniConfigService bahmniConfigService;

    @Before
    public void setUp() throws Exception {
        executeDataSet("configDataSetup.xml");
    }

    @Test
    public void shouldRefuseConfigCreateForAccountWithoutManageGlobalProperties() {
        LowPrivilegeUser.signIn();

        try {
            bahmniConfigService.save(newConfig());
            fail("expected APIAuthenticationException");
        } catch (APIAuthenticationException expected) {
            // refused as intended
        }
    }

    @Test
    public void shouldRefuseConfigUpdateForAccountWithoutManageGlobalProperties() {
        LowPrivilegeUser.signIn();

        try {
            bahmniConfigService.update(newConfig());
            fail("expected APIAuthenticationException");
        } catch (APIAuthenticationException expected) {
            // refused as intended
        }
    }

    @Test
    public void shouldStillCreateConfigForAdministrator() {
        BahmniConfig saved = bahmniConfigService.save(newConfig());

        assertNotNull(saved.getUuid());
    }

    @Test
    public void shouldStillReadConfigForAccountWithoutPrivileges() {
        LowPrivilegeUser.signIn();

        assertNotNull(bahmniConfigService.get("clinical", "app.json"));
    }

    private BahmniConfig newConfig() {
        BahmniConfig config = new BahmniConfig();
        config.setAppName("registration");
        config.setConfigName("app.json");
        config.setConfig("config");
        return config;
    }
}
