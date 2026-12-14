package org.openmrs.module.bahmniemrapi.encountertransaction.service;

import org.openmrs.Patient;
import org.openmrs.annotation.Authorized;
import org.openmrs.module.bahmniemrapi.encountertransaction.contract.BahmniEncounterSearchParameters;
import org.openmrs.module.bahmniemrapi.encountertransaction.contract.BahmniEncounterTransaction;
import org.openmrs.module.emrapi.encounter.domain.EncounterTransaction;
import org.openmrs.util.PrivilegeConstants;

import java.util.Date;

public interface BahmniEncounterTransactionService {
    @Authorized(PrivilegeConstants.EDIT_ENCOUNTERS)
    BahmniEncounterTransaction save(BahmniEncounterTransaction encounterTransaction);

    BahmniEncounterTransaction save(BahmniEncounterTransaction encounterTransaction, Patient patient, Date visitStartDate, Date visitEndDate);

    @Authorized(PrivilegeConstants.GET_ENCOUNTERS)
    EncounterTransaction find(BahmniEncounterSearchParameters encounterSearchParameters);

    @Authorized(PrivilegeConstants.EDIT_ENCOUNTERS)
    void delete(BahmniEncounterTransaction bahmniEncounterTransaction);
}
