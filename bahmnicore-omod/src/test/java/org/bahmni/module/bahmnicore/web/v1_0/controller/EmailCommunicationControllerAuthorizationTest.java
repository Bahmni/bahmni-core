package org.bahmni.module.bahmnicore.web.v1_0.controller;

import org.bahmni.module.bahmnicore.security.PrivilegeConstants;
import org.bahmni.module.bahmnicore.web.v1_0.contract.BahmniMailContent;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.Mockito;
import org.openmrs.api.APIAuthenticationException;
import org.openmrs.api.AdministrationService;
import org.openmrs.api.PatientService;
import org.openmrs.api.context.Context;

import static org.junit.Assert.fail;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.MockitoAnnotations.initMocks;

public class EmailCommunicationControllerAuthorizationTest {

    private static final String EMAIL_ENABLED_PROPERTY = "bahmni.enableEmailPrescriptionOption";

    @Mock
    private PatientService patientService;
    @Mock
    private AdministrationService administrationService;

    @InjectMocks
    private EmailCommunicationController controller;

    private MockedStatic<Context> contextMockedStatic;

    @Before
    public void setUp() {
        // inject first: loading the controller class initialises logging, which must not see a mocked Context
        initMocks(this);
        contextMockedStatic = Mockito.mockStatic(Context.class);
        contextMockedStatic.when(Context::getAdministrationService).thenReturn(administrationService);
        when(administrationService.getGlobalProperty(EMAIL_ENABLED_PROPERTY)).thenReturn("true");
    }

    @After
    public void tearDown() {
        contextMockedStatic.close();
    }

    @Test
    public void shouldRefuseSendingEmailWhenCallerLacksGetPatientsPrivilege() {
        contextMockedStatic.when(() -> Context.hasPrivilege(PrivilegeConstants.GET_PATIENTS)).thenReturn(false);
        contextMockedStatic.when(() -> Context.hasPrivilege(PrivilegeConstants.GET_ORDERS)).thenReturn(true);

        assertRefused();
    }

    @Test
    public void shouldRefuseSendingEmailWhenCallerLacksGetOrdersPrivilege() {
        contextMockedStatic.when(() -> Context.hasPrivilege(PrivilegeConstants.GET_PATIENTS)).thenReturn(true);
        contextMockedStatic.when(() -> Context.hasPrivilege(PrivilegeConstants.GET_ORDERS)).thenReturn(false);

        assertRefused();
    }

    @Test
    public void shouldProceedWhenCallerHasBothPrivileges() {
        contextMockedStatic.when(() -> Context.hasPrivilege(PrivilegeConstants.GET_PATIENTS)).thenReturn(true);
        contextMockedStatic.when(() -> Context.hasPrivilege(PrivilegeConstants.GET_ORDERS)).thenReturn(true);

        controller.sendEmail(new BahmniMailContent(), "patient-uuid");

        // past the privilege gate the controller looks the patient up
        verify(patientService).getPatientByUuid("patient-uuid");
    }

    private void assertRefused() {
        try {
            controller.sendEmail(new BahmniMailContent(), "patient-uuid");
            fail("expected APIAuthenticationException");
        } catch (APIAuthenticationException expected) {
            // refused as intended
        }

        verify(patientService, never()).getPatientByUuid(anyString());
    }
}
