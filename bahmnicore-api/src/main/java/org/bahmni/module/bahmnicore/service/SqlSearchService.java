package org.bahmni.module.bahmnicore.service;

import org.bahmni.module.bahmnicore.security.PrivilegeConstants;
import org.openmrs.annotation.Authorized;
import org.openmrs.module.webservices.rest.SimpleObject;

import java.util.List;
import java.util.Map;

public interface SqlSearchService {

    @Authorized(PrivilegeConstants.GET_PATIENTS)
    public List<SimpleObject> search(String sqlQuery, Map<String, String[]> params);

}
