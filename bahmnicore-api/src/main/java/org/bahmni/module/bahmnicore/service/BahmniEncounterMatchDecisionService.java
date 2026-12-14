package org.bahmni.module.bahmnicore.service;

import org.bahmni.module.bahmnicore.security.PrivilegeConstants;
import org.openmrs.annotation.Authorized;
import org.openmrs.module.bahmniemrapi.encountertransaction.contract.EncounterMatchRequest;
import org.openmrs.module.bahmniemrapi.encountertransaction.contract.EncounterMatchResponse;

public interface BahmniEncounterMatchDecisionService {

    @Authorized(PrivilegeConstants.GET_ENCOUNTERS)
    EncounterMatchResponse decideMatch(EncounterMatchRequest request);
}
