package org.bahmni.module.bahmnicore.service;

import org.bahmni.module.bahmnicore.model.BahmniAddressHierarchyEntry;
import org.bahmni.module.bahmnicore.security.PrivilegeConstants;
import org.openmrs.annotation.Authorized;

import java.util.List;

public interface BahmniAddressHierarchyService {
    @Authorized(PrivilegeConstants.GET_PATIENTS)
    List<BahmniAddressHierarchyEntry> getAddressHierarchyEntriesByUuid(List<String> uuids);
}
