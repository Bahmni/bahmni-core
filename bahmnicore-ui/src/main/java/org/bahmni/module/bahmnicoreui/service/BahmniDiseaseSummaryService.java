package org.bahmni.module.bahmnicoreui.service;

import org.bahmni.module.bahmnicore.security.PrivilegeConstants;
import org.bahmni.module.bahmnicoreui.contract.DiseaseDataParams;
import org.bahmni.module.bahmnicoreui.contract.DiseaseSummaryData;
import org.openmrs.annotation.Authorized;

public interface BahmniDiseaseSummaryService {

    @Authorized(PrivilegeConstants.GET_OBS)
    DiseaseSummaryData getDiseaseSummary(String patientUuid, DiseaseDataParams queryParams);
}


