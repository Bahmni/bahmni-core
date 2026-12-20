package org.openmrs.module.bahmniemrapi.disposition.service;

import org.openmrs.Encounter;
import org.openmrs.api.context.Context;
import org.springframework.aop.AfterReturningAdvice;

import java.lang.reflect.Method;
import java.util.List;

/**
 * Fires after EncounterService.saveEncounter()/voidEncounter() actually persist, so new Order
 * rows can reference the encounter without Hibernate rejecting it as still-transient. Wired via
 * config.xml's <advicePoint> on EncounterService, same pattern as EncounterAdvice.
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
