package org.openmrs.module.bahmniemrapi.disposition.service;

import org.openmrs.Encounter;

/**
 * Marks an ADT order's fulfillerStatus COMPLETED once the real-world disposition (admit,
 * transfer, discharge, undo discharge) actually happens, per fhir2Extension.adtDispositionRules.
 */
public interface AdtOrderFulfillmentService {

    /**
     * Fulfils the pending ADT order matching a just-saved encounter's type (ADMIT requires an
     * existing order; DISCHARGE/TRANSFER auto-create one, already COMPLETED, if none is pending).
     */
    void fulfilBySave(Encounter savedEncounter);

    /**
     * Fulfils the pending ADT order matching a just-voided encounter's type (UNDO_DISCHARGE).
     */
    void fulfilByVoiding(Encounter voidedEncounter);
}
