package org.bahmni.module.bahmnicore.forms2.service;

import org.bahmni.module.bahmnicore.forms2.contract.FormDetails;
import org.bahmni.module.bahmnicore.forms2.contract.FormType;
import org.bahmni.module.bahmnicore.security.PrivilegeConstants;
import org.openmrs.annotation.Authorized;

import java.util.Collection;

public interface BahmniFormDetailsService {
    @Authorized(PrivilegeConstants.GET_FORMS)
    Collection<FormDetails> getFormDetails(String patientUuid, FormType formType, int numberOfVisits);

    @Authorized(PrivilegeConstants.GET_FORMS)
    Collection<FormDetails> getFormDetails(String patientUuid, FormType formType, String visitUuid, String patientProgramUuid);
}
