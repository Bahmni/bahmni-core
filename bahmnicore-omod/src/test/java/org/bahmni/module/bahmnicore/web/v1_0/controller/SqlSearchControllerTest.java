package org.bahmni.module.bahmnicore.web.v1_0.controller;

import org.bahmni.module.bahmnicore.service.SqlSearchService;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.Mockito;
import org.openmrs.api.AdministrationService;
import org.openmrs.api.context.Context;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.junit.Assert.assertEquals;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.MockitoAnnotations.initMocks;

public class SqlSearchControllerTest {

    @Mock
    private SqlSearchService sqlSearchService;
    @Mock
    private AdministrationService administrationService;
    @InjectMocks
    private SqlSearchController controller;

    private MockedStatic<Context> contextMockedStatic;

    @Before
    public void setUp() {
        initMocks(this);
        contextMockedStatic = Mockito.mockStatic(Context.class);
        contextMockedStatic.when(Context::isAuthenticated).thenReturn(true);
    }

    @After
    public void tearDown() {
        contextMockedStatic.close();
    }

    @Test
    public void shouldDelegateSqlSearchToTheServiceWhichEnforcesPerQueryPrivileges() throws Exception {
        controller.search("emrapi.sqlSearch.activePatients", new MockHttpServletRequest());

        verify(sqlSearchService).search(eq("emrapi.sqlSearch.activePatients"), anyMap());
    }

    @Test
    public void shouldDelegateACustomMappedQueryToTheService() throws Exception {
        controller.search("emrapi.sqlSearch.drugStock", new MockHttpServletRequest());

        verify(sqlSearchService).search(eq("emrapi.sqlSearch.drugStock"), anyMap());
    }

    @Test
    public void shouldReadAGlobalPropertyThroughTheAdministrationService() {
        when(administrationService.getGlobalProperty("mrs.genders")).thenReturn("{\"M\":\"Male\"}");

        assertEquals("{\"M\":\"Male\"}", controller.retrieve("mrs.genders"));
    }
}
