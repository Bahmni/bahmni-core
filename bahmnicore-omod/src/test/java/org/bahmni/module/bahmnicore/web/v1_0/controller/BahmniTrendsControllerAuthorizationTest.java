package org.bahmni.module.bahmnicore.web.v1_0.controller;

import org.bahmni.module.bahmnicore.security.PrivilegeConstants;
import org.bahmni.module.bahmnicore.service.BahmniObsService;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.Mockito;
import org.openmrs.api.APIAuthenticationException;
import org.openmrs.api.context.Context;

import java.util.ArrayList;

import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.MockitoAnnotations.initMocks;

public class BahmniTrendsControllerAuthorizationTest {

    @Mock
    private BahmniObsService bahmniObsService;

    private BahmniTrendsController controller;
    private MockedStatic<Context> contextMockedStatic;

    @Before
    public void setUp() {
        initMocks(this);
        // build the controller first: loading its class initialises logging, which must not see a mocked Context
        controller = new BahmniTrendsController(bahmniObsService);
        contextMockedStatic = Mockito.mockStatic(Context.class);
    }

    @After
    public void tearDown() {
        contextMockedStatic.close();
    }

    private void denyGetObs() {
        contextMockedStatic.when(() -> Context.hasPrivilege(PrivilegeConstants.GET_OBS)).thenReturn(false);
    }

    @Test
    public void shouldRefuseObservationTrendsWhenCallerLacksGetObsPrivilege() {
        denyGetObs();

        try {
            controller.get("patient-uuid");
            fail("expected APIAuthenticationException");
        } catch (APIAuthenticationException expected) {
            // refused as intended
        }

        verify(bahmniObsService, never()).getObsForPerson(anyString());
    }

    @Test
    public void shouldRefuseNumericConceptsWhenCallerLacksGetObsPrivilege() {
        denyGetObs();

        try {
            controller.getConceptsfor("patient-uuid");
            fail("expected APIAuthenticationException");
        } catch (APIAuthenticationException expected) {
            // refused as intended
        }

        verify(bahmniObsService, never()).getNumericConceptsForPerson(anyString());
    }

    @Test
    public void shouldReturnObservationTrendsWhenCallerHasGetObsPrivilege() {
        contextMockedStatic.when(() -> Context.hasPrivilege(PrivilegeConstants.GET_OBS)).thenReturn(true);
        when(bahmniObsService.getObsForPerson("patient-uuid")).thenReturn(new ArrayList<>());

        assertTrue(controller.get("patient-uuid").isEmpty());

        verify(bahmniObsService).getObsForPerson("patient-uuid");
    }
}
