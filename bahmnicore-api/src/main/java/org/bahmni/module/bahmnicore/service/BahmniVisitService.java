package org.bahmni.module.bahmnicore.service;

import org.bahmni.module.bahmnicore.security.PrivilegeConstants;
import org.openmrs.Encounter;
import org.openmrs.Visit;
import org.openmrs.annotation.Authorized;

import java.util.List;

public interface BahmniVisitService {
    @Authorized(PrivilegeConstants.GET_VISITS)
    public Visit getLatestVisit(String patientUuid, String conceptName);

    @Authorized(PrivilegeConstants.GET_VISITS)
    Visit getVisitSummary(String visitUuid);

    @Authorized(PrivilegeConstants.GET_VISITS)
    List<Encounter> getAdmitAndDischargeEncounters(Integer visitId);
}
