package org.openmrs.module.bahmniemrapi.disposition.service;

import org.codehaus.jackson.JsonNode;
import org.codehaus.jackson.map.ObjectMapper;
import org.openmrs.CareSetting;
import org.openmrs.Concept;
import org.openmrs.ConceptAnswer;
import org.openmrs.ConceptMap;
import org.openmrs.Encounter;
import org.openmrs.EncounterProvider;
import org.openmrs.Order;
import org.openmrs.OrderType;
import org.openmrs.Patient;
import org.openmrs.Provider;
import org.openmrs.api.AdministrationService;
import org.openmrs.api.ConceptService;
import org.openmrs.api.OrderService;
import org.openmrs.parameter.OrderSearchCriteria;
import org.openmrs.parameter.OrderSearchCriteriaBuilder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Reads fhir2Extension.adtOrderTypeName and fhir2Extension.adtDispositionRules — the same global
 * properties fhir2-addl-extension's DispositionOrderTypeResolverImpl/OpenmrsAppContext already
 * treat as authoritative — via the generic AdministrationService rather than a compile-time
 * dependency on that module, matching how the rest of bahmni-core already reads global
 * properties owned by other modules (e.g. BahmniEncounterTransactionServiceImpl reading
 * "bahmni.visitMatcher").
 */
@Service
public class AdtOrderFulfillmentServiceImpl implements AdtOrderFulfillmentService {

    private static final String PROP_ADT_ORDER_TYPE_NAME = "fhir2Extension.adtOrderTypeName";

    private static final String DEFAULT_ADT_ORDER_TYPE_NAME = "ADT Order";

    private static final String PROP_ADT_DISPOSITION_RULES = "fhir2Extension.adtDispositionRules";

    private static final String EMRAPI_CONCEPT_SOURCE_NAME = "org.openmrs.module.emrapi";

    // ADMIT and UNDO_DISCHARGE must only ever complete a genuinely pre-existing order — the
    // whole premise of a patient being queue-visible for these is that one was placed from
    // apps-frontend first. DISCHARGE/TRANSFER done directly in Bed Management with nothing
    // ordered first is normal and expected, so those are allowed to auto-create (see
    // buildCompletedOrder). Matches AdtOrderFulfillmentService's documented contract.
    private static final Set<String> CODES_NEVER_AUTO_CREATED =
            new HashSet<>(Arrays.asList("ADMIT", "UNDO_DISCHARGE"));

    private final OrderService orderService;

    private final ConceptService conceptService;

    private final AdministrationService administrationService;

    @Autowired
    public AdtOrderFulfillmentServiceImpl(OrderService orderService, ConceptService conceptService,
                                           @Qualifier("adminService") AdministrationService administrationService) {
        this.orderService = orderService;
        this.conceptService = conceptService;
        this.administrationService = administrationService;
    }

    @Override
    @Transactional
    public void fulfilBySave(Encounter savedEncounter) {
        if (savedEncounter == null || savedEncounter.getEncounterType() == null) {
            return;
        }
        String encounterTypeName = savedEncounter.getEncounterType().getName();
        for (String code : codesFulfilledByEncounterType(encounterTypeName, false)) {
            fulfil(code, savedEncounter);
        }
    }

    @Override
    @Transactional
    public void fulfilByVoiding(Encounter voidedEncounter) {
        if (voidedEncounter == null || voidedEncounter.getEncounterType() == null) {
            return;
        }
        String encounterTypeName = voidedEncounter.getEncounterType().getName();
        for (String code : codesFulfilledByEncounterType(encounterTypeName, true)) {
            fulfil(code, voidedEncounter);
        }
    }

    private void fulfil(String dispositionCode, Encounter fulfillingEncounter) {
        OrderType adtOrderType = orderService.getOrderTypeByName(getAdtOrderTypeName());
        Concept answerConcept = conceptForCode(dispositionCode);
        Patient patient = fulfillingEncounter.getPatient();
        if (adtOrderType == null || answerConcept == null || patient == null) {
            return;
        }

        Order pendingOrder = findPendingOrder(patient, adtOrderType, answerConcept);
        if (pendingOrder != null) {
            // orderService.saveOrder() refuses outright to touch an already-persisted order
            // (throws Order.cannot.edit.existing — orders are immutable once saved). Fulfiller
            // status is core's one sanctioned exception to that, same mechanism a lab/pharmacy
            // order uses to report a result back; it only updates fulfillerStatus, not
            // encounter/dateActivated, which stay as when the order was originally placed.
            orderService.updateOrderFulfillerStatus(pendingOrder, Order.FulfillerStatus.COMPLETED, null);
            return;
        }

        if (CODES_NEVER_AUTO_CREATED.contains(dispositionCode)) {
            return;
        }

        Order newOrder = buildCompletedOrder(adtOrderType, answerConcept, patient, fulfillingEncounter);
        if (newOrder != null) {
            orderService.saveOrder(newOrder, null);
        }
    }

    private Order findPendingOrder(Patient patient, OrderType adtOrderType, Concept answerConcept) {
        // getOrders(Patient, CareSetting, OrderType, boolean) rejects a null CareSetting outright
        // (OrderServiceImpl throws "CareSetting is required") — the OrderSearchCriteria overload
        // is the one that actually supports searching across all care settings.
        OrderSearchCriteria searchCriteria = new OrderSearchCriteriaBuilder()
                .setPatient(patient).setOrderTypes(Collections.singletonList(adtOrderType)).setIncludeVoided(false)
                .build();
        List<Order> candidates = orderService.getOrders(searchCriteria);
        Order mostRecent = null;
        for (Order order : candidates) {
            if (order.getVoided() || order.getAction() == Order.Action.DISCONTINUE) {
                continue;
            }
            if (order.getFulfillerStatus() == Order.FulfillerStatus.COMPLETED) {
                continue;
            }
            if (!answerConcept.equals(order.getConcept())) {
                continue;
            }
            if (mostRecent == null || effectiveDate(order).after(effectiveDate(mostRecent))) {
                mostRecent = order;
            }
        }
        return mostRecent;
    }

    private Order buildCompletedOrder(OrderType adtOrderType, Concept answerConcept, Patient patient,
                                       Encounter fulfillingEncounter) {
        Provider orderer = firstActiveProvider(fulfillingEncounter);
        CareSetting outpatient = orderService.getCareSettingByName(CareSetting.CareSettingType.OUTPATIENT.toString());
        if (orderer == null || outpatient == null) {
            return null;
        }
        Order order = new Order();
        order.setAction(Order.Action.NEW);
        order.setCareSetting(outpatient);
        order.setOrderType(adtOrderType);
        order.setConcept(answerConcept);
        order.setPatient(patient);
        order.setEncounter(fulfillingEncounter);
        order.setOrderer(orderer);
        order.setUrgency(Order.Urgency.ROUTINE);
        order.setFulfillerStatus(Order.FulfillerStatus.COMPLETED);
        order.setDateActivated(fulfillingEncounter.getEncounterDatetime());
        order.setUuid(UUID.randomUUID().toString());
        return order;
    }

    private Provider firstActiveProvider(Encounter encounter) {
        for (EncounterProvider encounterProvider : encounter.getActiveEncounterProviders()) {
            if (encounterProvider.getProvider() != null) {
                return encounterProvider.getProvider();
            }
        }
        return null;
    }

    private Concept conceptForCode(String emrapiCode) {
        Concept dispositionConcept = conceptService.getConceptByMapping("Disposition", EMRAPI_CONCEPT_SOURCE_NAME);
        if (dispositionConcept == null) {
            return null;
        }
        for (ConceptAnswer conceptAnswer : dispositionConcept.getAnswers(false)) {
            Concept answer = conceptAnswer.getAnswerConcept();
            if (answer != null && hasEmrapiMapping(answer, emrapiCode)) {
                return answer;
            }
        }
        return null;
    }

    private boolean hasEmrapiMapping(Concept concept, String code) {
        if (concept.getConceptMappings() == null) {
            return false;
        }
        for (ConceptMap conceptMap : concept.getConceptMappings()) {
            if (conceptMap.getConceptReferenceTerm() == null
                    || conceptMap.getConceptReferenceTerm().getConceptSource() == null) {
                continue;
            }
            if (EMRAPI_CONCEPT_SOURCE_NAME.equals(conceptMap.getConceptReferenceTerm().getConceptSource().getName())
                    && code.equals(conceptMap.getConceptReferenceTerm().getCode())) {
                return true;
            }
        }
        return false;
    }

    /**
     * @param byVoiding true to return codes whose rule has fulfilledByVoiding=true (Undo
     *            Discharge voids a DISCHARGE encounter), false for codes fulfilled by this
     *            encounter type simply being saved (everything else)
     */
    private Set<String> codesFulfilledByEncounterType(String encounterTypeName, boolean byVoiding) {
        Set<String> codes = new HashSet<>();
        JsonNode rules = parseDispositionRules();
        if (rules == null) {
            return codes;
        }
        Iterator<Map.Entry<String, JsonNode>> fields = rules.getFields();
        while (fields.hasNext()) {
            Map.Entry<String, JsonNode> entry = fields.next();
            JsonNode rule = entry.getValue();
            boolean ruleIsByVoiding = rule.path("fulfilledByVoiding").asBoolean(false);
            if (ruleIsByVoiding != byVoiding) {
                continue;
            }
            for (JsonNode encounterType : rule.path("fulfilledByEncounterTypes")) {
                if (encounterTypeName.equals(encounterType.getTextValue())) {
                    codes.add(entry.getKey());
                    break;
                }
            }
        }
        return codes;
    }

    private JsonNode parseDispositionRules() {
        String json = administrationService.getGlobalProperty(PROP_ADT_DISPOSITION_RULES);
        if (!StringUtils.hasText(json)) {
            return null;
        }
        try {
            return new ObjectMapper().readTree(json);
        }
        catch (Exception e) {
            return null;
        }
    }

    private String getAdtOrderTypeName() {
        return administrationService.getGlobalProperty(PROP_ADT_ORDER_TYPE_NAME, DEFAULT_ADT_ORDER_TYPE_NAME);
    }

    private static Date effectiveDate(Order order) {
        return order.getDateActivated() != null ? order.getDateActivated() : order.getDateCreated();
    }
}
