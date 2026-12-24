package org.openmrs.module.bahmniemrapi.disposition.service;

import org.junit.Before;
import org.junit.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.openmrs.CareSetting;
import org.openmrs.Concept;
import org.openmrs.ConceptAnswer;
import org.openmrs.ConceptMap;
import org.openmrs.ConceptMapType;
import org.openmrs.ConceptReferenceTerm;
import org.openmrs.ConceptSource;
import org.openmrs.Encounter;
import org.openmrs.EncounterType;
import org.openmrs.Order;
import org.openmrs.OrderType;
import org.openmrs.Patient;
import org.openmrs.Person;
import org.openmrs.api.AdministrationService;
import org.openmrs.api.ConceptService;
import org.openmrs.api.OrderService;
import org.openmrs.module.bahmniemrapi.builder.EncounterBuilder;
import org.openmrs.parameter.OrderSearchCriteria;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

public class AdtOrderFulfillmentServiceImplTest {

    private static final String ADT_ORDER_TYPE_NAME = "ADT Order";

    private static final String EMRAPI_SOURCE_NAME = "org.openmrs.module.emrapi";

    private static final String ADT_DISPOSITION_RULES =
            "{\"ADMIT\":{\"fulfilledByEncounterTypes\":[\"ADMISSION\"]},"
                    + "\"DISCHARGE\":{\"fulfilledByEncounterTypes\":[\"DISCHARGE\"]},"
                    + "\"TRANSFER\":{\"fulfilledByEncounterTypes\":[\"TRANSFER\"]},"
                    + "\"UNDO_DISCHARGE\":{\"fulfilledByEncounterTypes\":[\"DISCHARGE\"],\"fulfilledByVoiding\":true}}";

    @Mock
    private OrderService orderService;

    @Mock
    private ConceptService conceptService;

    @Mock
    private AdministrationService administrationService;

    private AdtOrderFulfillmentService adtOrderFulfillmentService;

    private OrderType adtOrderType;

    private Concept dispositionConcept;

    private Concept admitAnswerConcept;

    private Concept dischargeAnswerConcept;

    private Concept undoDischargeAnswerConcept;

    private Concept transferAnswerConcept;

    @Before
    public void setUp() {
        MockitoAnnotations.initMocks(this);
        adtOrderFulfillmentService = new AdtOrderFulfillmentServiceImpl(orderService, conceptService, administrationService);

        when(administrationService.getGlobalProperty("fhir2Extension.adtOrderTypeName", "ADT Order"))
                .thenReturn(ADT_ORDER_TYPE_NAME);
        when(administrationService.getGlobalProperty("fhir2Extension.adtDispositionRules"))
                .thenReturn(ADT_DISPOSITION_RULES);

        adtOrderType = new OrderType();
        adtOrderType.setName(ADT_ORDER_TYPE_NAME);
        when(orderService.getOrderTypeByName(ADT_ORDER_TYPE_NAME)).thenReturn(adtOrderType);

        admitAnswerConcept = conceptWithEmrapiMapping("ADMIT");
        dischargeAnswerConcept = conceptWithEmrapiMapping("DISCHARGE");
        undoDischargeAnswerConcept = conceptWithEmrapiMapping("UNDO_DISCHARGE");
        transferAnswerConcept = conceptWithEmrapiMapping("TRANSFER");
        dispositionConcept = new Concept();
        dispositionConcept.addAnswer(new ConceptAnswer(admitAnswerConcept));
        dispositionConcept.addAnswer(new ConceptAnswer(dischargeAnswerConcept));
        dispositionConcept.addAnswer(new ConceptAnswer(undoDischargeAnswerConcept));
        dispositionConcept.addAnswer(new ConceptAnswer(transferAnswerConcept));
        when(conceptService.getConceptByMapping("Disposition", EMRAPI_SOURCE_NAME)).thenReturn(dispositionConcept);
    }

    private static OrderSearchCriteria excludingVoided() {
        return argThat(new org.mockito.ArgumentMatcher<OrderSearchCriteria>() {

            @Override
            public boolean matches(OrderSearchCriteria argument) {
                return argument != null && !argument.getIncludeVoided();
            }
        });
    }

    private Concept conceptWithEmrapiMapping(String code) {
        Concept concept = new Concept();
        ConceptSource source = new ConceptSource();
        source.setName(EMRAPI_SOURCE_NAME);
        ConceptReferenceTerm term = new ConceptReferenceTerm();
        term.setConceptSource(source);
        term.setCode(code);
        ConceptMap conceptMap = new ConceptMap();
        conceptMap.setConceptReferenceTerm(term);
        conceptMap.setConceptMapType(new ConceptMapType());
        concept.getConceptMappings().add(conceptMap);
        return concept;
    }

    private Encounter encounterOfType(String encounterTypeName, Date encounterDatetime) {
        EncounterType encounterType = new EncounterType();
        encounterType.setName(encounterTypeName);
        Patient patient = new Patient(new Person(1));
        return new EncounterBuilder().withEncounterType(encounterType).withPatient(patient.getPerson())
                .withProvider(new Person(2)).withDatetime(encounterDatetime).build();
    }

    private Encounter encounterOfTypeInVisit(String encounterTypeName, Date encounterDatetime, org.openmrs.Visit visit) {
        EncounterType encounterType = new EncounterType();
        encounterType.setName(encounterTypeName);
        Patient patient = new Patient(new Person(1));
        return new EncounterBuilder().withEncounterType(encounterType).withPatient(patient.getPerson())
                .withProvider(new Person(2)).withDatetime(encounterDatetime).withVisit(visit).build();
    }

    private Order pendingOrder(Concept concept, Patient patient) {
        Order order = new Order();
        order.setOrderType(adtOrderType);
        order.setConcept(concept);
        order.setPatient(patient);
        order.setVoided(false);
        order.setAction(Order.Action.NEW);
        return order;
    }

    private Order pendingOrderInVisit(Concept concept, Patient patient, org.openmrs.Visit visit) {
        Order order = pendingOrder(concept, patient);
        Encounter orderEncounter = new EncounterBuilder().withPatient(patient.getPerson()).withVisit(visit).build();
        order.setEncounter(orderEncounter);
        return order;
    }

    @Test
    public void shouldMarkPendingAdmitOrderCompletedWhenAdmissionEncounterIsSaved() {
        Date encounterDatetime = new Date();
        Encounter admissionEncounter = encounterOfType("ADMISSION", encounterDatetime);
        Patient patient = admissionEncounter.getPatient();

        Order pendingAdmitOrder = pendingOrder(admitAnswerConcept, patient);
        when(orderService.getOrders(excludingVoided()))
                .thenReturn(Arrays.asList(pendingAdmitOrder));

        adtOrderFulfillmentService.fulfilBySave(admissionEncounter);

        verify(orderService, times(1)).updateOrderFulfillerStatus(pendingAdmitOrder, Order.FulfillerStatus.COMPLETED, null);
        verify(orderService, never()).saveOrder(eq(pendingAdmitOrder), isNull());
    }

    @Test
    public void shouldNotCreateAnAdmitOrderWhenNoneIsPending() {
        Encounter admissionEncounter = encounterOfType("ADMISSION", new Date());
        Patient patient = admissionEncounter.getPatient();

        when(orderService.getOrders(excludingVoided()))
                .thenReturn(new ArrayList<Order>());
        when(orderService.getCareSettingByName(CareSetting.CareSettingType.OUTPATIENT.toString()))
                .thenReturn(new CareSetting());

        adtOrderFulfillmentService.fulfilBySave(admissionEncounter);

        verify(orderService, never()).saveOrder(any(Order.class), isNull());
    }

    @Test
    public void shouldNotCreateAnUndoDischargeOrderWhenNoneIsPending() {
        Encounter dischargeEncounter = encounterOfType("DISCHARGE", new Date());
        Patient patient = dischargeEncounter.getPatient();

        when(orderService.getOrders(excludingVoided()))
                .thenReturn(new ArrayList<Order>());
        when(orderService.getCareSettingByName(CareSetting.CareSettingType.OUTPATIENT.toString()))
                .thenReturn(new CareSetting());

        adtOrderFulfillmentService.fulfilByVoiding(dischargeEncounter);

        verify(orderService, never()).saveOrder(any(Order.class), isNull());
    }

    @Test
    public void shouldCreateAlreadyCompletedOrderForDirectDischargeWhenNoOrderWasPending() {
        Date encounterDatetime = new Date();
        Encounter dischargeEncounter = encounterOfType("DISCHARGE", encounterDatetime);
        Patient patient = dischargeEncounter.getPatient();

        when(orderService.getOrders(excludingVoided()))
                .thenReturn(new ArrayList<Order>());
        CareSetting outpatient = new CareSetting();
        when(orderService.getCareSettingByName(CareSetting.CareSettingType.OUTPATIENT.toString())).thenReturn(outpatient);

        adtOrderFulfillmentService.fulfilBySave(dischargeEncounter);

        ArgumentCaptor<Order> orderCaptor = ArgumentCaptor.forClass(Order.class);
        verify(orderService, times(1)).saveOrder(orderCaptor.capture(), isNull());
        Order createdOrder = orderCaptor.getValue();
        assertEquals(Order.FulfillerStatus.COMPLETED, createdOrder.getFulfillerStatus());
        assertEquals(dischargeAnswerConcept, createdOrder.getConcept());
        assertEquals(dischargeEncounter, createdOrder.getEncounter());
        assertEquals(encounterDatetime, createdOrder.getDateActivated());
        assertEquals(null, createdOrder.getPreviousOrder());
    }

    @Test
    public void shouldDeriveCareSettingFromTheMostRecentExistingAdtOrderWhenAutoCreating() {
        Date encounterDatetime = new Date();
        Encounter dischargeEncounter = encounterOfType("DISCHARGE", encounterDatetime);
        Patient patient = dischargeEncounter.getPatient();

        CareSetting inpatient = new CareSetting();
        Order olderOrder = pendingOrder(admitAnswerConcept, patient);
        olderOrder.setCareSetting(new CareSetting());
        olderOrder.setDateActivated(new Date(encounterDatetime.getTime() - 20000));
        olderOrder.setFulfillerStatus(Order.FulfillerStatus.COMPLETED);

        Order mostRecentOrder = pendingOrder(undoDischargeAnswerConcept, patient);
        mostRecentOrder.setCareSetting(inpatient);
        mostRecentOrder.setDateActivated(new Date(encounterDatetime.getTime() - 10000));
        mostRecentOrder.setFulfillerStatus(Order.FulfillerStatus.COMPLETED);

        when(orderService.getOrders(excludingVoided()))
                .thenReturn(Arrays.asList(olderOrder, mostRecentOrder));

        adtOrderFulfillmentService.fulfilBySave(dischargeEncounter);

        ArgumentCaptor<Order> orderCaptor = ArgumentCaptor.forClass(Order.class);
        verify(orderService, times(1)).saveOrder(orderCaptor.capture(), isNull());
        assertEquals(inpatient, orderCaptor.getValue().getCareSetting());
        verify(orderService, never()).getCareSettingByName(org.mockito.ArgumentMatchers.anyString());
    }

    @Test
    public void shouldMarkPendingUndoDischargeOrderFulfilledWhenDischargeEncounterIsVoided() {
        Date voidDatetime = new Date();
        Encounter dischargeEncounter = encounterOfType("DISCHARGE", new Date(voidDatetime.getTime() - 100000));
        Patient patient = dischargeEncounter.getPatient();

        Order pendingUndoDischargeOrder = pendingOrder(undoDischargeAnswerConcept, patient);
        when(orderService.getOrders(excludingVoided()))
                .thenReturn(Arrays.asList(pendingUndoDischargeOrder));

        adtOrderFulfillmentService.fulfilByVoiding(dischargeEncounter);

        verify(orderService, times(1)).updateOrderFulfillerStatus(pendingUndoDischargeOrder, Order.FulfillerStatus.COMPLETED, null);
        verify(orderService, never()).saveOrder(eq(pendingUndoDischargeOrder), isNull());
    }

    @Test
    public void shouldDoNothingWhenEncounterTypeFulfilsNoConfiguredDisposition() {
        Encounter consultationEncounter = encounterOfType("CONSULTATION", new Date());

        adtOrderFulfillmentService.fulfilBySave(consultationEncounter);

        verify(orderService, never()).getOrders(any(OrderSearchCriteria.class));
        verify(orderService, never()).saveOrder(any(Order.class), isNull());
    }

    @Test
    public void shouldDoNothingWhenDispositionRulesJsonIsMalformed() {
        when(administrationService.getGlobalProperty("fhir2Extension.adtDispositionRules"))
                .thenReturn("not-valid-json");
        Encounter admissionEncounter = encounterOfType("ADMISSION", new Date());

        adtOrderFulfillmentService.fulfilBySave(admissionEncounter);

        verify(orderService, never()).getOrders(any(OrderSearchCriteria.class));
        verify(orderService, never()).saveOrder(any(Order.class), isNull());
    }

    @Test
    public void shouldReuseParsedDispositionRulesWhenGlobalPropertyValueIsUnchanged() {
        Encounter admissionEncounter = encounterOfType("ADMISSION", new Date());
        Patient patient = admissionEncounter.getPatient();

        Order pendingAdmitOrder = pendingOrder(admitAnswerConcept, patient);
        when(orderService.getOrders(excludingVoided()))
                .thenReturn(Arrays.asList(pendingAdmitOrder));

        adtOrderFulfillmentService.fulfilBySave(admissionEncounter);
        adtOrderFulfillmentService.fulfilBySave(admissionEncounter);

        verify(orderService, times(2)).updateOrderFulfillerStatus(pendingAdmitOrder, Order.FulfillerStatus.COMPLETED,
                null);
    }

    @Test
    public void shouldReparseDispositionRulesWhenGlobalPropertyValueChanges() {
        Encounter admissionEncounter = encounterOfType("ADMISSION", new Date());
        Patient patient = admissionEncounter.getPatient();

        Order pendingAdmitOrder = pendingOrder(admitAnswerConcept, patient);
        when(orderService.getOrders(excludingVoided()))
                .thenReturn(Arrays.asList(pendingAdmitOrder));

        adtOrderFulfillmentService.fulfilBySave(admissionEncounter);

        when(administrationService.getGlobalProperty("fhir2Extension.adtDispositionRules"))
                .thenReturn("{\"ADMIT\":{\"fulfilledByEncounterTypes\":[\"CONSULTATION\"]}}");

        adtOrderFulfillmentService.fulfilBySave(admissionEncounter);

        verify(orderService, times(1)).updateOrderFulfillerStatus(pendingAdmitOrder, Order.FulfillerStatus.COMPLETED,
                null);
    }

    @Test
    public void shouldSkipAlreadyCompletedAndVoidedCandidatesWhenFindingPendingOrder() {
        Encounter admissionEncounter = encounterOfType("ADMISSION", new Date());
        Patient patient = admissionEncounter.getPatient();

        Order completedOrder = pendingOrder(admitAnswerConcept, patient);
        completedOrder.setFulfillerStatus(Order.FulfillerStatus.COMPLETED);

        Order voidedOrder = pendingOrder(admitAnswerConcept, patient);
        voidedOrder.setVoided(true);

        Order genuinelyPendingOrder = pendingOrder(admitAnswerConcept, patient);

        when(orderService.getOrders(excludingVoided()))
                .thenReturn(Arrays.asList(completedOrder, voidedOrder, genuinelyPendingOrder));

        adtOrderFulfillmentService.fulfilBySave(admissionEncounter);

        verify(orderService, times(1)).updateOrderFulfillerStatus(genuinelyPendingOrder, Order.FulfillerStatus.COMPLETED, null);
        verify(orderService, never()).updateOrderFulfillerStatus(completedOrder, Order.FulfillerStatus.COMPLETED, null);
        verify(orderService, never()).updateOrderFulfillerStatus(voidedOrder, Order.FulfillerStatus.COMPLETED, null);
    }

    @Test
    public void shouldSkipStoppedAndExpiredCandidatesWhenFindingPendingOrder() {
        Encounter admissionEncounter = encounterOfType("ADMISSION", new Date());
        Patient patient = admissionEncounter.getPatient();

        Order stoppedOrder = pendingOrder(admitAnswerConcept, patient);
        stoppedOrder.setDateStopped(new Date());

        Order expiredOrder = pendingOrder(admitAnswerConcept, patient);
        expiredOrder.setAutoExpireDate(new Date(System.currentTimeMillis() - 86400000L));

        Order genuinelyPendingOrder = pendingOrder(admitAnswerConcept, patient);

        when(orderService.getOrders(excludingVoided()))
                .thenReturn(Arrays.asList(stoppedOrder, expiredOrder, genuinelyPendingOrder));

        adtOrderFulfillmentService.fulfilBySave(admissionEncounter);

        verify(orderService, times(1)).updateOrderFulfillerStatus(genuinelyPendingOrder, Order.FulfillerStatus.COMPLETED, null);
        verify(orderService, never()).updateOrderFulfillerStatus(stoppedOrder, Order.FulfillerStatus.COMPLETED, null);
        verify(orderService, never()).updateOrderFulfillerStatus(expiredOrder, Order.FulfillerStatus.COMPLETED, null);
    }

    @Test
    public void shouldNotCompleteAnOrderFromADifferentStillOpenVisit() {
        org.openmrs.Visit otherOpenVisit = new org.openmrs.Visit(1);
        org.openmrs.Visit fulfillingVisit = new org.openmrs.Visit(2);

        Encounter transferEncounter = encounterOfTypeInVisit("TRANSFER", new Date(), fulfillingVisit);
        Patient patient = transferEncounter.getPatient();

        Order unrelatedPendingTransfer = pendingOrderInVisit(transferAnswerConcept, patient, otherOpenVisit);
        when(orderService.getOrders(excludingVoided()))
                .thenReturn(Arrays.asList(unrelatedPendingTransfer));

        adtOrderFulfillmentService.fulfilBySave(transferEncounter);

        verify(orderService, never()).updateOrderFulfillerStatus(any(Order.class), eq(Order.FulfillerStatus.COMPLETED),
                isNull());
    }

    @Test
    public void shouldCompleteAnOrderFromADifferentButAlreadyClosedVisit() {
        org.openmrs.Visit closedVisit = new org.openmrs.Visit(1);
        closedVisit.setStopDatetime(new Date());
        org.openmrs.Visit fulfillingVisit = new org.openmrs.Visit(2);

        Encounter admissionEncounter = encounterOfTypeInVisit("ADMISSION", new Date(), fulfillingVisit);
        Patient patient = admissionEncounter.getPatient();

        Order stalePendingAdmit = pendingOrderInVisit(admitAnswerConcept, patient, closedVisit);
        when(orderService.getOrders(excludingVoided()))
                .thenReturn(Arrays.asList(stalePendingAdmit));

        adtOrderFulfillmentService.fulfilBySave(admissionEncounter);

        verify(orderService, times(1)).updateOrderFulfillerStatus(stalePendingAdmit, Order.FulfillerStatus.COMPLETED, null);
    }

    @Test
    public void shouldNotCreateADuplicateOrderWhenEncounterIsResavedAfterAlreadyBeingFulfilled() {
        Date encounterDatetime = new Date();
        Encounter dischargeEncounter = encounterOfType("DISCHARGE", encounterDatetime);
        Patient patient = dischargeEncounter.getPatient();

        Order alreadyCompletedOrder = pendingOrder(dischargeAnswerConcept, patient);
        alreadyCompletedOrder.setEncounter(dischargeEncounter);
        alreadyCompletedOrder.setFulfillerStatus(Order.FulfillerStatus.COMPLETED);
        when(orderService.getOrders(excludingVoided()))
                .thenReturn(Arrays.asList(alreadyCompletedOrder));

        adtOrderFulfillmentService.fulfilBySave(dischargeEncounter);

        verify(orderService, never()).saveOrder(any(Order.class), isNull());
        verify(orderService, never()).updateOrderFulfillerStatus(any(Order.class), eq(Order.FulfillerStatus.COMPLETED),
                isNull());
    }
}
