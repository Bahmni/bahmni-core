package org.openmrs.module.bahmniemrapi.disposition.service;

import org.junit.Before;
import org.junit.Test;
import org.mockito.MockedStatic;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.MockitoAnnotations;
import org.openmrs.Encounter;
import org.openmrs.api.context.Context;
import org.openmrs.util.PrivilegeConstants;

import java.lang.reflect.Method;

import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

public class AdtOrderFulfillmentEncounterAdviceTest {

    @Mock
    private AdtOrderFulfillmentService adtOrderFulfillmentService;

    private AdtOrderFulfillmentEncounterAdvice advice;

    @Before
    public void setUp() {
        MockitoAnnotations.initMocks(this);
        advice = new AdtOrderFulfillmentEncounterAdvice(adtOrderFulfillmentService);
    }

    @Test
    public void shouldFulfilBySaveAfterSaveEncounterReturnsANonVoidedEncounter() throws Exception {
        Encounter encounter = new Encounter();
        encounter.setVoided(false);

        advice.afterReturning(encounter, fakeMethod("saveEncounter"), new Object[] { encounter }, null);

        verify(adtOrderFulfillmentService).fulfilBySave(encounter);
        verify(adtOrderFulfillmentService, never()).fulfilByVoiding(encounter);
    }

    @Test
    public void shouldFulfilByVoidingAfterSaveEncounterReturnsAnAlreadyVoidedEncounter() throws Exception {
        Encounter encounter = new Encounter();
        encounter.setVoided(true);

        advice.afterReturning(encounter, fakeMethod("saveEncounter"), new Object[] { encounter }, null);

        verify(adtOrderFulfillmentService).fulfilByVoiding(encounter);
        verify(adtOrderFulfillmentService, never()).fulfilBySave(encounter);
    }

    @Test
    public void shouldFulfilByVoidingAfterVoidEncounterReturns() throws Exception {
        Encounter encounter = new Encounter();

        advice.afterReturning(encounter, fakeMethod("voidEncounter"), new Object[] { encounter, "reason" }, null);

        verify(adtOrderFulfillmentService).fulfilByVoiding(encounter);
    }

    @Test
    public void shouldDoNothingForUnrelatedEncounterServiceMethods() throws Exception {
        Encounter encounter = new Encounter();

        advice.afterReturning(encounter, fakeMethod("getEncounterByUuid"), new Object[] { "uuid" }, null);

        verify(adtOrderFulfillmentService, never()).fulfilBySave(encounter);
        verify(adtOrderFulfillmentService, never()).fulfilByVoiding(encounter);
    }

    @Test
    public void shouldDoNothingWhenReturnValueIsNotAnEncounter() throws Exception {
        advice.afterReturning("not-an-encounter", fakeMethod("saveEncounter"), new Object[] {}, null);

        verify(adtOrderFulfillmentService, never()).fulfilBySave(org.mockito.ArgumentMatchers.any(Encounter.class));
        verify(adtOrderFulfillmentService, never()).fulfilByVoiding(org.mockito.ArgumentMatchers.any(Encounter.class));
    }

    @Test
    public void shouldDoNothingWhenNoAdtOrderFulfillmentServiceIsRegistered() throws Exception {
        AdtOrderFulfillmentEncounterAdvice adviceWithoutService = new AdtOrderFulfillmentEncounterAdvice(null);
        Encounter encounter = new Encounter();

        adviceWithoutService.afterReturning(encounter, fakeMethod("saveEncounter"), new Object[] { encounter }, null);
    }

    @Test
    public void shouldNotPropagateAnExceptionFromTheFulfillmentService() throws Exception {
        Encounter encounter = new Encounter();
        encounter.setUuid("some-uuid");
        org.mockito.Mockito.doThrow(new RuntimeException("boom")).when(adtOrderFulfillmentService).fulfilBySave(encounter);

        advice.afterReturning(encounter, fakeMethod("saveEncounter"), new Object[] { encounter }, null);
    }

    @Test
    public void shouldProxyOrderPrivilegesWhileFulfillingWhenASessionIsOpen() throws Exception {
        try (MockedStatic<Context> contextMockedStatic = Mockito.mockStatic(Context.class)) {
            contextMockedStatic.when(Context::isSessionOpen).thenReturn(true);
            Encounter encounter = new Encounter();
            encounter.setVoided(false);

            advice.afterReturning(encounter, fakeMethod("saveEncounter"), new Object[] { encounter }, null);

            verify(adtOrderFulfillmentService).fulfilBySave(encounter);
            contextMockedStatic.verify(() -> Context.addProxyPrivilege(PrivilegeConstants.GET_ORDERS));
            contextMockedStatic.verify(() -> Context.addProxyPrivilege(PrivilegeConstants.ADD_ORDERS));
            contextMockedStatic.verify(() -> Context.addProxyPrivilege(PrivilegeConstants.EDIT_ORDERS));
            contextMockedStatic.verify(() -> Context.addProxyPrivilege(PrivilegeConstants.GET_ORDER_TYPES));
            contextMockedStatic.verify(() -> Context.addProxyPrivilege(PrivilegeConstants.GET_CARE_SETTINGS));
            contextMockedStatic.verify(() -> Context.removeProxyPrivilege(PrivilegeConstants.GET_ORDERS));
            contextMockedStatic.verify(() -> Context.removeProxyPrivilege(PrivilegeConstants.ADD_ORDERS));
            contextMockedStatic.verify(() -> Context.removeProxyPrivilege(PrivilegeConstants.EDIT_ORDERS));
            contextMockedStatic.verify(() -> Context.removeProxyPrivilege(PrivilegeConstants.GET_ORDER_TYPES));
            contextMockedStatic.verify(() -> Context.removeProxyPrivilege(PrivilegeConstants.GET_CARE_SETTINGS));
        }
    }

    private Method fakeMethod(String name) throws NoSuchMethodException {
        for (Method method : FakeTarget.class.getDeclaredMethods()) {
            if (method.getName().equals(name)) {
                return method;
            }
        }
        throw new NoSuchMethodException(name);
    }

    @SuppressWarnings("unused")
    private static class FakeTarget {

        void saveEncounter(Encounter encounter) {
        }

        void voidEncounter(Encounter encounter, String reason) {
        }

        void getEncounterByUuid(String uuid) {
        }
    }
}
