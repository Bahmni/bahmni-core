package org.bahmni.module.bahmnicore.service;

import org.bahmni.module.bahmnicore.security.PrivilegeConstants;
import org.openmrs.Concept;
import org.openmrs.ConceptAnswer;
import org.openmrs.Drug;
import org.openmrs.annotation.Authorized;
import org.openmrs.module.emrapi.encounter.domain.EncounterTransaction;

import java.util.Collection;
import java.util.List;

public interface BahmniConceptService {
    @Authorized(PrivilegeConstants.GET_CONCEPTS)
    EncounterTransaction.Concept getConceptByName(String conceptName);

    @Authorized(PrivilegeConstants.GET_CONCEPTS)
    Collection<ConceptAnswer> searchByQuestion(String questionConcept, String query);
    @Authorized(PrivilegeConstants.GET_CONCEPTS)
    Collection<Drug> getDrugsByConceptSetName(String conceptSetName, String searchTerm);

    @Authorized(PrivilegeConstants.GET_CONCEPTS)
    Concept getConceptByFullySpecifiedName(String drug);

    @Authorized(PrivilegeConstants.GET_CONCEPTS)
    List<Concept> getConceptsByFullySpecifiedName(List<String> conceptNames);
}
