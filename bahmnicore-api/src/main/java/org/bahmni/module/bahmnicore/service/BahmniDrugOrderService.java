package org.bahmni.module.bahmnicore.service;

import org.bahmni.module.bahmnicore.contract.drugorder.DrugOrderConfigResponse;
import org.bahmni.module.bahmnicore.security.PrivilegeConstants;
import org.openmrs.Concept;
import org.openmrs.DrugOrder;
import org.openmrs.Encounter;
import org.openmrs.Order;
import org.openmrs.Patient;
import org.openmrs.Visit;
import org.openmrs.annotation.Authorized;
import org.openmrs.module.bahmniemrapi.drugorder.contract.BahmniDrugOrder;

import java.text.ParseException;
import java.util.Collection;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Set;

public interface BahmniDrugOrderService {
    @Authorized(PrivilegeConstants.GET_ORDERS)
    List<DrugOrder> getActiveDrugOrders(String patientUuid, Date startDate, Date endDate);

    @Authorized(PrivilegeConstants.GET_ORDERS)
    List<DrugOrder> getActiveDrugOrders(String patientUuid);

    @Authorized(PrivilegeConstants.GET_ORDERS)
    List<DrugOrder> getPrescribedDrugOrders(List<String> visitUuids, String patientUuid, Boolean includeActiveVisit,
                                            Integer numberOfVisit, Date startDate, Date endDate, Boolean getEffectiveOrdersOnly);

    @Authorized(PrivilegeConstants.GET_ORDERS)
    List<DrugOrder> getPrescribedDrugOrdersForConcepts(Patient patient, Boolean includeActiveVisit, List<Visit> visits, List<Concept> concepts, Date startDate, Date endDate);

    @Authorized(PrivilegeConstants.GET_ORDERS)
    DrugOrderConfigResponse getConfig();

    @Authorized(PrivilegeConstants.GET_ORDERS)
    List<Order> getAllDrugOrders(String patientUuid, String patientProgramUuid, Set<Concept> conceptsForDrugs,
                                 Set<Concept> drugConceptsToBeExcluded, Collection<Encounter> encounters) throws ParseException;

    @Authorized(PrivilegeConstants.GET_ORDERS)
    Map<String,DrugOrder> getDiscontinuedDrugOrders(List<DrugOrder> drugOrders);

    @Authorized(PrivilegeConstants.GET_ORDERS)
    List<DrugOrder> getInactiveDrugOrders(String patientUuid, Set<Concept> concepts, Set<Concept> drugConceptsToBeExcluded,
                                          Collection<Encounter> encountersByPatientProgramUuid);

    @Authorized(PrivilegeConstants.GET_ORDERS)
    List<BahmniDrugOrder> getDrugOrders(String patientUuid, Boolean isActive, Set<Concept> conceptsToFilter, Set<Concept> conceptsToExclude,
                                        String patientProgramUuid) throws ParseException;

    @Authorized(PrivilegeConstants.GET_ORDERS)
    DrugOrder getDrugOrderByOrderId(String orderId);
}
