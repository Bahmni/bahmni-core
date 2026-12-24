package org.openmrs.module.bahmniemrapi.disposition.service;

import org.openmrs.Encounter;
import org.openmrs.api.context.Context;
import org.openmrs.util.PrivilegeConstants;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.aop.AfterReturningAdvice;

import java.lang.reflect.Method;
import java.util.List;

/**
 * Fires after EncounterService.saveEncounter()/voidEncounter() actually persist, so new Order
 * rows can reference the encounter without Hibernate rejecting it as still-transient. Wired via
 * config.xml's <advicePoint> on EncounterService, same pattern as EncounterAdvice.
 */
public class AdtOrderFulfillmentEncounterAdvice implements AfterReturningAdvice {

    private static final Logger log = LoggerFactory.getLogger(AdtOrderFulfillmentEncounterAdvice.class);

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
        boolean sessionOpen = Context.isSessionOpen();
        try {
            if (sessionOpen) {
                Context.addProxyPrivilege(PrivilegeConstants.GET_ORDERS);
                Context.addProxyPrivilege(PrivilegeConstants.ADD_ORDERS);
                Context.addProxyPrivilege(PrivilegeConstants.EDIT_ORDERS);
                Context.addProxyPrivilege(PrivilegeConstants.GET_ORDER_TYPES);
                Context.addProxyPrivilege(PrivilegeConstants.GET_CARE_SETTINGS);
            }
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
        catch (Exception e) {
            log.error("ADT order fulfilment failed for encounter " + encounter.getUuid(), e);
        }
        finally {
            if (sessionOpen) {
                Context.removeProxyPrivilege(PrivilegeConstants.GET_ORDERS);
                Context.removeProxyPrivilege(PrivilegeConstants.ADD_ORDERS);
                Context.removeProxyPrivilege(PrivilegeConstants.EDIT_ORDERS);
                Context.removeProxyPrivilege(PrivilegeConstants.GET_ORDER_TYPES);
                Context.removeProxyPrivilege(PrivilegeConstants.GET_CARE_SETTINGS);
            }
        }
    }
}
