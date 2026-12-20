package org.bahmni.module.bahmnicore.service.impl;

import org.bahmni.module.bahmnicore.security.PrivilegeConstants;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.Mockito;
import org.openmrs.api.APIAuthenticationException;
import org.openmrs.api.AdministrationService;
import org.openmrs.api.context.Context;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.HashMap;
import java.util.Map;

import static java.util.Arrays.asList;
import static java.util.Collections.singletonList;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.fail;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.MockitoAnnotations.initMocks;

public class SqlSearchServiceImplTest {

    static {
        // Initialize log4j before any OpenMRS class loads: OpenmrsConfigurationFactory's
        // startup customisations call back into Context, which recurses into log4j if the
        // first logger being created is Context's own, blowing up the class initializer.
        Logger logger = LoggerFactory.getLogger(SqlSearchServiceImplTest.class);
        logger.debug("logging initialized");
    }

    @Mock
    private AdministrationService administrationService;
    @Mock
    private SqlSearchParamStoreImpl searchParamStore;

    private SqlSearchServiceImpl sqlSearchService;

    private MockedStatic<Context> contextMockedStatic;

    @Before
    public void setUp() {
        initMocks(this);
        contextMockedStatic = Mockito.mockStatic(Context.class);
        contextMockedStatic.when(Context::isAuthenticated).thenReturn(true);
        sqlSearchService = new SqlSearchServiceImpl();
        sqlSearchService.setAdministrationService(administrationService);
        sqlSearchService.setSearchParamStore(searchParamStore);
    }

    @After
    public void tearDown() {
        contextMockedStatic.close();
    }

    @Test
    public void shouldRequireGetPatientsForQueriesWithoutAnExplicitMapping() {
        when(administrationService.getGlobalProperty(SqlSearchServiceImpl.PRIVILEGE_MAP_PROPERTY)).thenReturn(null);

        assertEquals(singletonList(PrivilegeConstants.GET_PATIENTS),
                sqlSearchService.requiredPrivilegesFor("emrapi.sqlSearch.activePatients"));
    }

    @Test
    public void shouldReadPerQueryPrivilegesFromTheMap() {
        when(administrationService.getGlobalProperty(SqlSearchServiceImpl.PRIVILEGE_MAP_PROPERTY))
                .thenReturn("emrapi.sqlSearch.drugStock=View Drug Stock;\n"
                        + "emrapi.sqlSearch.labOrders = Get Patients, Get Orders");

        assertEquals(singletonList("View Drug Stock"),
                sqlSearchService.requiredPrivilegesFor("emrapi.sqlSearch.drugStock"));
        assertEquals(asList("Get Patients", "Get Orders"),
                sqlSearchService.requiredPrivilegesFor("emrapi.sqlSearch.labOrders"));
    }

    @Test
    public void shouldIgnoreEntriesForOtherQueryIds() {
        when(administrationService.getGlobalProperty(SqlSearchServiceImpl.PRIVILEGE_MAP_PROPERTY))
                .thenReturn("emrapi.sqlSearch.drugStock=View Drug Stock");

        assertEquals(singletonList(PrivilegeConstants.GET_PATIENTS),
                sqlSearchService.requiredPrivilegesFor("emrapi.sqlSearch.activePatients"));
    }

    @Test
    public void shouldFallBackToGetPatientsWhenAMappingEntryNamesNoPrivilege() {
        when(administrationService.getGlobalProperty(SqlSearchServiceImpl.PRIVILEGE_MAP_PROPERTY))
                .thenReturn("emrapi.sqlSearch.drugStock=;");

        assertEquals(singletonList(PrivilegeConstants.GET_PATIENTS),
                sqlSearchService.requiredPrivilegesFor("emrapi.sqlSearch.drugStock"));
    }

    @Test
    public void shouldRefuseSearchWhenUnauthenticated() {
        contextMockedStatic.when(Context::isAuthenticated).thenReturn(false);
        when(administrationService.getGlobalProperty(SqlSearchServiceImpl.PRIVILEGE_MAP_PROPERTY))
                .thenReturn(null);

        try {
            sqlSearchService.search("emrapi.sqlSearch.activePatients", anyParams());
            fail("expected APIAuthenticationException");
        } catch (APIAuthenticationException expected) {
            // refused as intended
        }

        verify(administrationService, never()).getGlobalProperty("emrapi.sqlSearch.activePatients");
    }

    @Test
    public void shouldRefuseSearchWhenCallerLacksTheDefaultPrivilege() {
        contextMockedStatic.when(() -> Context.hasPrivilege(PrivilegeConstants.GET_PATIENTS)).thenReturn(false);
        when(administrationService.getGlobalProperty(SqlSearchServiceImpl.PRIVILEGE_MAP_PROPERTY))
                .thenReturn(null);

        try {
            sqlSearchService.search("emrapi.sqlSearch.activePatients", anyParams());
            fail("expected APIAuthenticationException");
        } catch (APIAuthenticationException expected) {
            // refused as intended
        }

        // the caller must not learn the query text, or even that the query exists
        verify(administrationService, never()).getGlobalProperty("emrapi.sqlSearch.activePatients");
    }

    @Test
    public void shouldRefuseSearchWhenCallerMissesOneOfTheMappedPrivileges() {
        when(administrationService.getGlobalProperty(SqlSearchServiceImpl.PRIVILEGE_MAP_PROPERTY))
                .thenReturn("emrapi.sqlSearch.labOrders=Get Patients, Get Orders");
        contextMockedStatic.when(() -> Context.hasPrivilege(PrivilegeConstants.GET_PATIENTS)).thenReturn(true);
        contextMockedStatic.when(() -> Context.hasPrivilege("Get Orders")).thenReturn(false);

        try {
            sqlSearchService.search("emrapi.sqlSearch.labOrders", anyParams());
            fail("expected APIAuthenticationException");
        } catch (APIAuthenticationException expected) {
            // refused as intended
        }

        verify(administrationService, never()).getGlobalProperty("emrapi.sqlSearch.labOrders");
    }

    @Test
    public void shouldLetTheCallerThroughWhenTheyHoldAllMappedPrivileges() {
        when(administrationService.getGlobalProperty(SqlSearchServiceImpl.PRIVILEGE_MAP_PROPERTY))
                .thenReturn("emrapi.sqlSearch.labOrders=Get Patients, Get Orders");
        contextMockedStatic.when(() -> Context.hasPrivilege(PrivilegeConstants.GET_PATIENTS)).thenReturn(true);
        contextMockedStatic.when(() -> Context.hasPrivilege("Get Orders")).thenReturn(true);

        sqlSearchService.assertCallerMayRun("emrapi.sqlSearch.labOrders");
    }

    @Test
    public void shouldExposeThePrivilegeMapPropertyNameForAdministrators() {
        assertEquals("bahmni.sqlSearch.privilegeMap", SqlSearchServiceImpl.PRIVILEGE_MAP_PROPERTY);
        assertThat(SqlSearchServiceImpl.DEFAULT_REQUIRED_PRIVILEGES, contains("Get Patients"));
    }

    private Map<String, String[]> anyParams() {
        return new HashMap<>();
    }
}
