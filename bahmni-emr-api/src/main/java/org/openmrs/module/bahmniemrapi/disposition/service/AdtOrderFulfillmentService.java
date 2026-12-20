package org.openmrs.module.bahmniemrapi.disposition.service;

import org.openmrs.Encounter;

/**
 * Closes the loop between a real-world ADT action (a patient actually being admitted,
 * transferred, discharged, or un-discharged in Bed Management) and the FHIR ServiceRequest/Order
 * that represents that disposition.
 * <p>
 * Which disposition code(s) a given encounter save/void fulfils is read from the
 * fhir2Extension.adtDispositionRules global property's "fulfilledByEncounterTypes" (and
 * "fulfilledByVoiding") entries — the same configuration fhir2-addl-extension's
 * DispositionOrderLifecycleServiceImpl already treats as authoritative — read here via
 * AdministrationService rather than a compile-time dependency on that module, matching how the
 * rest of bahmni-core already reads global properties owned by other modules.
 * <p>
 * Two cases, both ending the same way — the matching order's fulfillerStatus is set to
 * {@link org.openmrs.Order.FulfillerStatus#COMPLETED}:
 * <ul>
 * <li>An ADT order was placed ahead of time from the consultation pad and is still pending
 * (not voided, not discontinued, not already COMPLETED) — that existing order is updated in
 * place and its encounter reference is set to the encounter that just fulfilled it, rather than
 * a second order being created.</li>
 * <li>No such order exists — the disposition was done directly in Bed Management with nothing
 * ordered first. A new order is created, already COMPLETED, so the disposition still has a
 * ServiceRequest representation (the new Disposition widget reads ServiceRequests only) and a
 * consistent historical record either way it happened.</li>
 * </ul>
 * This is the single place fulfillerStatus gets written for ADT orders — the authoritative
 * signal readers (emrapi.sqlSearch.patientsTo* worklist queries, the duplicate-order guard in
 * fhir2-addl-extension, and ServiceRequest.status translation) should prefer over re-deriving
 * "is this order done" from a live, visit-scoped encounter scan.
 */
public interface AdtOrderFulfillmentService {

    /**
     * Resolves which disposition code(s) a just-saved, non-voided encounter of this type fulfils
     * (per adtDispositionRules' fulfilledByEncounterTypes, excluding any code whose rule has
     * fulfilledByVoiding=true, since those are only fulfilled by voiding — see
     * {@link #fulfilByVoiding}), and marks the patient's matching pending ADT order COMPLETED.
     * <p>
     * For ADMIT, a pending order is required — the whole premise of a patient being queue-visible
     * for Admit is that one was placed from apps-frontend, so no order is ever auto-created here.
     * For DISCHARGE/TRANSFER, a disposition done directly from Bed Management with nothing
     * ordered first is normal, so a new order is created, already COMPLETED, when none is
     * pending.
     * <p>
     * A no-op if the saved encounter's type fulfils no configured code, or if the ADT Order order
     * type or the resolved disposition's answer concept cannot be found.
     */
    void fulfilBySave(Encounter savedEncounter);

    /**
     * Resolves which disposition code(s) a just-voided encounter of this type fulfils by voiding
     * (per adtDispositionRules' fulfilledByVoiding=true entries whose fulfilledByEncounterTypes
     * includes this encounter's type), and marks the patient's matching pending ADT order
     * COMPLETED. This only ever applies to UNDO_DISCHARGE today, which — like ADMIT — requires a
     * pending order to already exist; no order is auto-created here. A no-op if voiding this
     * encounter type fulfils no configured code.
     */
    void fulfilByVoiding(Encounter voidedEncounter);
}
