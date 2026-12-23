package org.bahmni.module.bahmnicore.web.v1_0.controller;

import org.bahmni.module.bahmnicore.security.PrivilegeConstants;
import org.bahmni.module.bahmnicore.service.BahmniVisitService;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.Mockito;
import org.openmrs.api.APIAuthenticationException;
import org.openmrs.api.VisitService;
import org.openmrs.api.context.Context;
import org.openmrs.module.bahmniemrapi.encountertransaction.service.BahmniEncounterTransactionService;

import static org.junit.Assert.assertNull;
import static org.junit.Assert.fail;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.MockitoAnnotations.initMocks;

public class BahmniVisitControllerAuthorizationTest {

    @Mock
    private VisitService visitService;
    @Mock
    private BahmniVisitService bahmniVisitService;
    @Mock
    private BahmniEncounterTransactionService bahmniEncounterTransactionService;

    private BahmniVisitController controller;
    private MockedStatic<Context> contextMockedStatic;

    @Before
    public void setUp() {
        initMocks(this);
        // build the controller first: loading its class initialises logging, which must not see a mocked Context
        controller = new BahmniVisitController(visitService, bahmniVisitService, bahmniEncounterTransactionService);
        contextMockedStatic = Mockito.mockStatic(Context.class);
    }

    @After
    public void tearDown() {
        contextMockedStatic.close();
    }

    @Test
    public void shouldRefuseVisitSummaryWhenCallerLacksGetVisitsPrivilege() {
        contextMockedStatic.when(() -> Context.hasPrivilege(PrivilegeConstants.GET_VISITS)).thenReturn(false);

        try {
            controller.getVisitInfo("visit-uuid");
            fail("expected APIAuthenticationException");
        } catch (APIAuthenticationException expected) {
            // refused as intended
        }

        verify(bahmniVisitService, never()).getVisitSummary(anyString());
    }

    @Test
    public void shouldLookUpVisitSummaryWhenCallerHasGetVisitsPrivilege() {
        contextMockedStatic.when(() -> Context.hasPrivilege(PrivilegeConstants.GET_VISITS)).thenReturn(true);

        assertNull(controller.getVisitInfo("visit-uuid"));

        verify(bahmniVisitService).getVisitSummary("visit-uuid");
    }
}
