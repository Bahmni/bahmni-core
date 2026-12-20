package org.bahmni.module.bahmnicore.service;

import org.bahmni.module.bahmnicore.security.PrivilegeConstants;
import org.openmrs.Concept;
import org.openmrs.Obs;
import org.openmrs.Order;
import org.openmrs.Visit;
import org.openmrs.annotation.Authorized;
import org.openmrs.module.bahmniemrapi.encountertransaction.contract.BahmniObservation;

import java.util.Collection;
import java.util.Date;
import java.util.List;

public interface BahmniObsService {
    @Authorized(PrivilegeConstants.GET_OBS)
    public List<Concept> getNumericConceptsForPerson(String personUUID);

    @Authorized(PrivilegeConstants.GET_OBS)
    public List<Obs> getObsForPerson(String identifier);

    @Authorized(PrivilegeConstants.GET_OBS)
    public Collection<BahmniObservation> getInitial(String patientUuid, Collection<Concept> conceptNames, Integer numberOfVisits, List<String> obsIgnoreList, Boolean filterOutOrderObs, Order order);

    @Authorized(PrivilegeConstants.GET_OBS)
    public Collection<BahmniObservation> getInitialObsByVisit(Visit visit, List<Concept> rootConcepts, List<String> obsIgnoreList, Boolean filterObsWithOrders);

    @Authorized(PrivilegeConstants.GET_OBS)
    public Collection<BahmniObservation> getLatest(String patientUuid, Collection<Concept> conceptNames, Integer numberOfVisits, List<String> obsIgnoreList, Boolean filterOutOrderObs, Order order);

    @Authorized(PrivilegeConstants.GET_OBS)
    public Collection<BahmniObservation> getLatestObsForConceptSetByVisit(String patientUuid, String conceptName, Integer visitId);

    @Authorized(PrivilegeConstants.GET_OBS)
    public Collection<BahmniObservation> getLatestObsByVisit(Visit visit, Collection<Concept> concepts, List<String> obsIgnoreList, Boolean filterObsWithOrders);

    @Authorized(PrivilegeConstants.GET_OBS)
    public Collection<BahmniObservation> getObservationsForOrder(String orderUuid);

    @Authorized(PrivilegeConstants.GET_OBS)
    public Collection<BahmniObservation> observationsFor(String patientUuid, Collection<Concept> concepts, Integer numberOfVisits, List<String> obsIgnoreList, Boolean filterOutOrderObs, Order order, Date startDate, Date endDate);

    @Authorized(PrivilegeConstants.GET_OBS)
    public Collection<BahmniObservation> observationsFor(String patientUuid, Concept rootConcept, Concept childConcept, Integer numberOfVisits, Date startDate, Date endDate, String patientProgramUuid);

    @Authorized(PrivilegeConstants.GET_OBS)
    public Collection<BahmniObservation> getObservationForVisit(String visitUuid, List<String> conceptNames, Collection<Concept> obsIgnoreList, Boolean filterOutOrders, Order order);

    @Authorized(PrivilegeConstants.GET_OBS)
    public Collection<BahmniObservation> getObservationsForEncounter(String encounterUuid, List<String> conceptNames);

    @Authorized(PrivilegeConstants.GET_OBS)
    public Collection<BahmniObservation> getObservationsForPatientProgram(String patientProgramUuid, List<String> conceptNames, List<String> obsIgnoreList);

    @Authorized(PrivilegeConstants.GET_OBS)
    public Collection<BahmniObservation> getLatestObservationsForPatientProgram(String patientProgramUuid, List<String> conceptNames, List<String> obsIgnoreList);

    @Authorized(PrivilegeConstants.GET_OBS)
    public Collection<BahmniObservation> getInitialObservationsForPatientProgram(String patientProgramUuid, List<String> conceptNames, List<String> obsIgnoreList);

    @Authorized(PrivilegeConstants.GET_OBS)
    BahmniObservation getBahmniObservationByUuid(String observationUuid);

    @Authorized(PrivilegeConstants.GET_OBS)
    BahmniObservation getRevisedBahmniObservationByUuid(String observationUuid);

    @Authorized(PrivilegeConstants.GET_OBS)
    Collection<BahmniObservation> getObsForFormBuilderForms(String patientUuid, List<String> formNames, Integer numberOfVisits, Date startDate, Date endDate, String patientProgramUuid);
}
