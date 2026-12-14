package org.bahmni.module.bahmnicore.service;

import org.openmrs.Concept;
import org.openmrs.ConceptSource;
import org.openmrs.annotation.Authorized;
import org.openmrs.module.bahmniemrapi.diagnosis.contract.BahmniDiagnosisRequest;
import org.openmrs.util.PrivilegeConstants;

import java.text.ParseException;
import java.util.Collection;
import java.util.List;

public interface BahmniDiagnosisService {
    @Authorized(PrivilegeConstants.DELETE_DIAGNOSES)
    void delete(String diagnosisObservationUuid);

    @Authorized(PrivilegeConstants.GET_DIAGNOSES)
    List<BahmniDiagnosisRequest> getBahmniDiagnosisByPatientAndVisit(String patientUuid,String visitUuid);

    @Authorized(PrivilegeConstants.GET_DIAGNOSES)
    List<BahmniDiagnosisRequest> getBahmniDiagnosisByPatientAndDate(String patientUuid, String date) throws ParseException;

    @Authorized(PrivilegeConstants.GET_GLOBAL_PROPERTIES)
    boolean isExternalTerminologyServerLookupNeeded();

    @Authorized(PrivilegeConstants.GET_CONCEPTS)
    Collection<Concept> getDiagnosisSets();

    @Authorized(PrivilegeConstants.GET_CONCEPT_SOURCES)
    List<ConceptSource> getConceptSourcesForDiagnosisSearch();
}
