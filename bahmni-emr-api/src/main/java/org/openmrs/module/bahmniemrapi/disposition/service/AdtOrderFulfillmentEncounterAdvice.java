package org.openmrs.module.bahmniemrapi.disposition.service;

import org.openmrs.Encounter;
import org.openmrs.api.context.Context;
import org.springframework.aop.AfterReturningAdvice;

import java.lang.reflect.Method;
import java.util.List;

/**
 * Fires after EncounterService.saveEncounter()/voidEncounter() actually complete, regardless of
 * caller — FHIR (Bed Management) or the old-clinic bahmniencounter REST path alike.
 *
 * A SaveHandler/VoidHandler was tried first, but RequiredDataAdvice (which drives them) is a
 * plain MethodBeforeAdvice — it runs handle() BEFORE the triggering encounter is actually
 * persisted. AdtOrderFulfillmentService needs to save new Order rows referencing that encounter
 * when auto-completing a direct Discharge/Transfer with nothing pending, which Hibernate rejects
 * as a reference to a still-transient instance until the encounter genuinely has an id. An
 * AfterReturningAdvice runs inside the same transaction/session right after the real save/void
 * returns — same established pattern as
 * org.bahmni.module.bahmnicore.events.advice.EncounterAdvice, wired the same way via
 * config.xml's <advicePoint> on EncounterService. Like EncounterAdvice, the module-level AOP
 * wiring instantiates this via its no-arg constructor (not Spring), so the collaborator is
 * resolved once there via Context, same as EncounterAdvice resolves its event publisher.
 */
public class AdtOrderFulfillmentEncounterAdvice implements AfterReturningAdvice {

    private static final String SAVE_METHOD = "saveEncounter";

    private static final String VOID_METHOD = "voidEncounter";

    private final AdtOrderFulfillmentService adtOrderFulfillmentService;

    public AdtOrderFulfillmentEncounterAdvice() {
        this(firstRegisteredComponent());
    }

    AdtOrderFulfillmentEncounterAdvice(AdtOrderFulfillmentService adtOrderFulfillmentService) {
        this.adtOrderFulfillmentService = adtOrderFulfillmentService;
    }

    private static AdtOrderFulfillmentService firstRegisteredComponent() {
        List<AdtOrderFulfillmentService> services = Context.getRegisteredComponents(AdtOrderFulfillmentService.class);
        return services.isEmpty() ? null : services.get(0);
    }

    @Override
    public void afterReturning(Object returnValue, Method method, Object[] arguments, Object target) {
        if (adtOrderFulfillmentService == null || !(returnValue instanceof Encounter)) {
            return;
        }
        Encounter encounter = (Encounter) returnValue;
        if (SAVE_METHOD.equals(method.getName())) {
            if (encounter.getVoided()) {
                adtOrderFulfillmentService.fulfilByVoiding(encounter);
            } else {
                adtOrderFulfillmentService.fulfilBySave(encounter);
            }
        }
        else if (VOID_METHOD.equals(method.getName())) {
            adtOrderFulfillmentService.fulfilByVoiding(encounter);
        }
    }
}
