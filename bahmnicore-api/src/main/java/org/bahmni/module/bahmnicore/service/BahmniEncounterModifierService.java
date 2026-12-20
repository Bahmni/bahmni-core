package org.bahmni.module.bahmnicore.service;

import org.bahmni.module.bahmnicore.contract.encounter.data.EncounterModifierData;
import org.bahmni.module.bahmnicore.encounterModifier.exception.CannotModifyEncounterException;
import org.bahmni.module.bahmnicore.security.PrivilegeConstants;
import org.openmrs.annotation.Authorized;

import java.io.IOException;

public interface BahmniEncounterModifierService {
    @Authorized(PrivilegeConstants.GET_ENCOUNTERS)
    public EncounterModifierData getModifiedEncounter(EncounterModifierData encounterModifierData) throws IllegalAccessException, IOException, InstantiationException, CannotModifyEncounterException;
}
