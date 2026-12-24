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
import org.openmrs.Visit;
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
import java.util.concurrent.atomic.AtomicReference;

/**
 * Reads fhir2Extension.adtOrderTypeName and fhir2Extension.adtDispositionRules via
 * AdministrationService rather than a compile-time dependency on fhir2-addl-extension.
 */
@Service
public class AdtOrderFulfillmentServiceImpl implements AdtOrderFulfillmentService {

    private static final String PROP_ADT_ORDER_TYPE_NAME = "fhir2Extension.adtOrderTypeName";

    private static final String DEFAULT_ADT_ORDER_TYPE_NAME = "ADT Order";

    private static final String PROP_ADT_DISPOSITION_RULES = "fhir2Extension.adtDispositionRules";

    private static final String EMRAPI_CONCEPT_SOURCE_NAME = "org.openmrs.module.emrapi";

    // ADMIT/UNDO_DISCHARGE must already exist as an order; DISCHARGE/TRANSFER can auto-create one.
    private static final Set<String> CODES_NEVER_AUTO_CREATED =
            new HashSet<>(Arrays.asList("ADMIT", "UNDO_DISCHARGE"));

    private final OrderService orderService;

    private final ConceptService conceptService;

    private final AdministrationService administrationService;

    private static final class RulesCacheEntry {

        private final String json;

        private final JsonNode rules;

        private RulesCacheEntry(String json, JsonNode rules) {
            this.json = json;
            this.rules = rules;
        }
    }

    private final AtomicReference<RulesCacheEntry> rulesCacheEntry = new AtomicReference<>();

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

        List<Order> candidates = getCandidateOrders(patient, adtOrderType);

        Order pendingOrder = findPendingOrder(candidates, answerConcept, fulfillingEncounter);
        if (pendingOrder != null) {
            // saveOrder() refuses to edit an already-persisted order; this is the sanctioned way
            // to update just the fulfiller status.
            orderService.updateOrderFulfillerStatus(pendingOrder, Order.FulfillerStatus.COMPLETED, null);
            return;
        }

        if (CODES_NEVER_AUTO_CREATED.contains(dispositionCode)) {
            return;
        }

        if (alreadyFulfilledByThisEncounter(candidates, answerConcept, fulfillingEncounter)) {
            return;
        }

        Order newOrder = buildCompletedOrder(adtOrderType, answerConcept, patient, fulfillingEncounter, candidates);
        if (newOrder != null) {
            orderService.saveOrder(newOrder, null);
        }
    }

    private List<Order> getCandidateOrders(Patient patient, OrderType adtOrderType) {
        // OrderSearchCriteria supports searching across all care settings, unlike the
        // getOrders(Patient, CareSetting, OrderType, boolean) overload, which requires one.
        OrderSearchCriteria searchCriteria = new OrderSearchCriteriaBuilder()
                .setPatient(patient).setOrderTypes(Collections.singletonList(adtOrderType)).setIncludeVoided(false)
                .build();
        return orderService.getOrders(searchCriteria);
    }

    private Order findPendingOrder(List<Order> candidates, Concept answerConcept, Encounter fulfillingEncounter) {
        Visit fulfillingVisit = fulfillingEncounter.getVisit();
        Order mostRecent = null;
        for (Order order : candidates) {
            if (order.getVoided() || order.getAction() == Order.Action.DISCONTINUE) {
                continue;
            }
            if (order.getFulfillerStatus() == Order.FulfillerStatus.COMPLETED) {
                continue;
            }
            if (order.getDateStopped() != null) {
                continue;
            }
            if (order.getAutoExpireDate() != null && order.getAutoExpireDate().before(new Date())) {
                continue;
            }
            if (!answerConcept.equals(order.getConcept())) {
                continue;
            }
            if (!isEligibleAcrossVisits(order, fulfillingVisit)) {
                continue;
            }
            if (mostRecent == null || effectiveDate(order).after(effectiveDate(mostRecent))) {
                mostRecent = order;
            }
        }
        return mostRecent;
    }

    private boolean alreadyFulfilledByThisEncounter(List<Order> candidates, Concept answerConcept,
                                                     Encounter fulfillingEncounter) {
        for (Order order : candidates) {
            if (order.getVoided() || !answerConcept.equals(order.getConcept())) {
                continue;
            }
            if (order.getEncounter() != null && fulfillingEncounter.getUuid().equals(order.getEncounter().getUuid())) {
                return true;
            }
        }
        return false;
    }

    // An order in the same visit as the fulfilling encounter is always eligible. An order in a
    // different visit is only eligible once that other visit is already closed — otherwise a
    // Transfer/Discharge encounter in one visit could complete an unrelated, still-active order
    // from a different concurrently-open visit of the same patient.
    private boolean isEligibleAcrossVisits(Order order, Visit fulfillingVisit) {
        Visit orderVisit = order.getEncounter() != null ? order.getEncounter().getVisit() : null;
        if (orderVisit == null || fulfillingVisit == null) {
            return true;
        }
        if (orderVisit.getVisitId() != null && orderVisit.getVisitId().equals(fulfillingVisit.getVisitId())) {
            return true;
        }
        return orderVisit.getVoided() || orderVisit.getStopDatetime() != null;
    }

    private Order buildCompletedOrder(OrderType adtOrderType, Concept answerConcept, Patient patient,
                                       Encounter fulfillingEncounter, List<Order> candidates) {
        Provider orderer = firstActiveProvider(fulfillingEncounter);
        CareSetting careSetting = mostRecentCareSetting(candidates);
        if (careSetting == null) {
            careSetting = orderService.getCareSettingByName(CareSetting.CareSettingType.OUTPATIENT.toString());
        }
        if (orderer == null || careSetting == null) {
            return null;
        }
        Order order = new Order();
        order.setAction(Order.Action.NEW);
        order.setCareSetting(careSetting);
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
     * @param byVoiding true for codes fulfilled by voiding this encounter type, false for codes
     *            fulfilled by it simply being saved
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
        RulesCacheEntry cached = rulesCacheEntry.get();
        if (cached != null && json.equals(cached.json)) {
            return cached.rules;
        }
        try {
            JsonNode parsed = new ObjectMapper().readTree(json);
            rulesCacheEntry.set(new RulesCacheEntry(json, parsed));
            return parsed;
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

    private static CareSetting mostRecentCareSetting(List<Order> candidates) {
        Order mostRecent = null;
        for (Order order : candidates) {
            if (order.getCareSetting() == null) {
                continue;
            }
            if (mostRecent == null || effectiveDate(order).after(effectiveDate(mostRecent))) {
                mostRecent = order;
            }
        }
        return mostRecent == null ? null : mostRecent.getCareSetting();
    }
}
