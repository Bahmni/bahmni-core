package org.bahmni.module.admin.config.service;

import org.bahmni.module.admin.config.model.BahmniConfig;
import org.openmrs.annotation.Authorized;
import org.openmrs.util.PrivilegeConstants;

import java.util.List;

public interface BahmniConfigService {
    BahmniConfig get(String appName, String configName);

    List<BahmniConfig> getAllFor(String appName);

    @Authorized(PrivilegeConstants.MANAGE_GLOBAL_PROPERTIES)
    BahmniConfig save(BahmniConfig bahmniConfig);

    @Authorized(PrivilegeConstants.MANAGE_GLOBAL_PROPERTIES)
    BahmniConfig update(BahmniConfig bahmniConfig);

    List<String> getAll();
}
