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

    private static final String QUERY_WITH_DEFAULT = "emrapi.sqlGet.wardsListDetails";
    private static final String QUERY_WITHOUT_DEFAULT = "emrapi.sqlSearch.activePatients";
    private static final String OVERRIDE_PROPERTY = QUERY_WITH_DEFAULT + SqlSearchServiceImpl.QUERY_PRIVILEGE_SUFFIX;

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
                sqlSearchService.requiredPrivilegesFor(QUERY_WITHOUT_DEFAULT));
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
                sqlSearchService.requiredPrivilegesFor(QUERY_WITHOUT_DEFAULT));
    }

    @Test
    public void shouldFallBackToGetPatientsWhenAMappingEntryNamesNoPrivilege() {
        when(administrationService.getGlobalProperty(SqlSearchServiceImpl.PRIVILEGE_MAP_PROPERTY))
                .thenReturn("emrapi.sqlSearch.drugStock=;");

        assertEquals(singletonList(PrivilegeConstants.GET_PATIENTS),
                sqlSearchService.requiredPrivilegesFor("emrapi.sqlSearch.drugStock"));
    }

    @Test
    public void shouldRequireTheShippedDefaultForQueriesThatExposeClinicalDetail() {
        when(administrationService.getGlobalProperty(OVERRIDE_PROPERTY)).thenReturn(null);
        when(administrationService.getGlobalProperty(SqlSearchServiceImpl.PRIVILEGE_MAP_PROPERTY)).thenReturn(null);

        assertEquals(singletonList(PrivilegeConstants.GET_OBS),
                sqlSearchService.requiredPrivilegesFor(QUERY_WITH_DEFAULT));
    }

    @Test
    public void shouldLetThePerQueryOverrideReplaceTheShippedDefault() {
        when(administrationService.getGlobalProperty(OVERRIDE_PROPERTY)).thenReturn(PrivilegeConstants.GET_VISITS);

        assertEquals(singletonList(PrivilegeConstants.GET_VISITS),
                sqlSearchService.requiredPrivilegesFor(QUERY_WITH_DEFAULT));
    }

    @Test
    public void shouldLetThePerQueryOverrideReplaceThePrivilegeMap() {
        when(administrationService.getGlobalProperty(OVERRIDE_PROPERTY)).thenReturn(PrivilegeConstants.GET_VISITS);
        when(administrationService.getGlobalProperty(SqlSearchServiceImpl.PRIVILEGE_MAP_PROPERTY))
                .thenReturn(QUERY_WITH_DEFAULT + "=Get Orders");

        assertEquals(singletonList(PrivilegeConstants.GET_VISITS),
                sqlSearchService.requiredPrivilegesFor(QUERY_WITH_DEFAULT));
    }

    @Test
    public void shouldTreatABlankPerQueryOverrideAsUnset() {
        when(administrationService.getGlobalProperty(OVERRIDE_PROPERTY)).thenReturn("   ");
        when(administrationService.getGlobalProperty(SqlSearchServiceImpl.PRIVILEGE_MAP_PROPERTY)).thenReturn(null);

        assertEquals(singletonList(PrivilegeConstants.GET_OBS),
                sqlSearchService.requiredPrivilegesFor(QUERY_WITH_DEFAULT));
    }

    @Test
    public void shouldTrimThePerQueryOverrideBeforeCheckingIt() {
        when(administrationService.getGlobalProperty(OVERRIDE_PROPERTY)).thenReturn("  Get Orders  ");

        assertEquals(singletonList(PrivilegeConstants.GET_ORDERS),
                sqlSearchService.requiredPrivilegesFor(QUERY_WITH_DEFAULT));
    }

    @Test
    public void shouldLetThePerQueryOverrideOptAQueryOutWithGetPatients() {
        when(administrationService.getGlobalProperty(OVERRIDE_PROPERTY)).thenReturn(PrivilegeConstants.GET_PATIENTS);

        assertEquals(singletonList(PrivilegeConstants.GET_PATIENTS),
                sqlSearchService.requiredPrivilegesFor(QUERY_WITH_DEFAULT));
    }

    @Test
    public void shouldRefuseSearchWhenUnauthenticated() {
        contextMockedStatic.when(Context::isAuthenticated).thenReturn(false);
        when(administrationService.getGlobalProperty(SqlSearchServiceImpl.PRIVILEGE_MAP_PROPERTY))
                .thenReturn(null);

        try {
            sqlSearchService.search(QUERY_WITHOUT_DEFAULT, anyParams());
            fail("expected APIAuthenticationException");
        } catch (APIAuthenticationException expected) {
            // refused as intended
        }

        verify(administrationService, never()).getGlobalProperty(QUERY_WITHOUT_DEFAULT);
    }

    @Test
    public void shouldRefuseSearchWhenCallerLacksTheDefaultPrivilege() {
        contextMockedStatic.when(() -> Context.hasPrivilege(PrivilegeConstants.GET_PATIENTS)).thenReturn(false);
        when(administrationService.getGlobalProperty(SqlSearchServiceImpl.PRIVILEGE_MAP_PROPERTY))
                .thenReturn(null);

        try {
            sqlSearchService.search(QUERY_WITHOUT_DEFAULT, anyParams());
            fail("expected APIAuthenticationException");
        } catch (APIAuthenticationException expected) {
            // refused as intended
        }

        // the caller must not learn the query text, or even that the query exists
        verify(administrationService, never()).getGlobalProperty(QUERY_WITHOUT_DEFAULT);
    }

    @Test
    public void shouldRefuseSearchWhenCallerLacksTheShippedDefault() {
        contextMockedStatic.when(() -> Context.hasPrivilege(PrivilegeConstants.GET_OBS)).thenReturn(false);
        when(administrationService.getGlobalProperty(OVERRIDE_PROPERTY)).thenReturn(null);
        when(administrationService.getGlobalProperty(SqlSearchServiceImpl.PRIVILEGE_MAP_PROPERTY)).thenReturn(null);

        try {
            sqlSearchService.search(QUERY_WITH_DEFAULT, anyParams());
            fail("expected APIAuthenticationException");
        } catch (APIAuthenticationException expected) {
            // refused as intended
        }

        verify(administrationService, never()).getGlobalProperty(QUERY_WITH_DEFAULT);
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
