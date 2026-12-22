package org.bahmni.module.bahmnicore.web.v1_0.controller;

import org.bahmni.module.bahmnicommons.api.visitlocation.BahmniVisitLocationService;
import org.bahmni.module.bahmnicore.security.PrivilegeConstants;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.Mockito;
import org.mockito.MockitoAnnotations;
import org.openmrs.Location;
import org.openmrs.LocationTag;
import org.openmrs.api.APIAuthenticationException;
import org.openmrs.api.LocationService;
import org.openmrs.api.context.Context;

import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;

import static org.junit.Assert.assertEquals;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

public class BahmniVisitLocationControllerTest {

    @Mock
    private BahmniVisitLocationService bahmniVisitLocationService;
    @Mock
    private LocationService locationService;

    private MockedStatic<Context> contextMockedStatic;
    private BahmniVisitLocationController bahmniVisitLocationController;

    @Before
    public void setUp() {
        MockitoAnnotations.initMocks(this);
        contextMockedStatic = Mockito.mockStatic(Context.class);
        contextMockedStatic.when(() -> Context.hasPrivilege(anyString())).thenReturn(true);
        bahmniVisitLocationController = new BahmniVisitLocationController(bahmniVisitLocationService);
    }

    @After
    public void tearDown() {
        contextMockedStatic.close();
    }

    @Test
    public void shouldReturnVisitLocationUuid() {
        when(bahmniVisitLocationService.getVisitLocationUuid("loginLocationUuid")).thenReturn("visitLocationUuid");

        HashMap<String, String> visitLocationInfo = bahmniVisitLocationController.getVisitLocationInfo("loginLocationUuid");

        assertEquals("visitLocationUuid", visitLocationInfo.get("uuid"));
    }

    @Test(expected = APIAuthenticationException.class)
    public void shouldNotReturnVisitLocationWithoutGetVisitsPrivilege() {
        contextMockedStatic.when(() -> Context.hasPrivilege(anyString())).thenReturn(false);

        bahmniVisitLocationController.getVisitLocationInfo("loginLocationUuid");
    }

    @Test
    public void shouldReturnFacilityLocation() {
        Location facilityLocation = location("facility", "Facility");
        LocationTag visitLocationTag = new LocationTag();
        visitLocationTag.setName("Visit Location");
        facilityLocation.setTags(new HashSet<>(Collections.singletonList(visitLocationTag)));
        Location loginLocation = location("login", "Login");
        loginLocation.setParentLocation(facilityLocation);
        loginLocation.setTags(new HashSet<>());

        when(Context.getLocationService()).thenReturn(locationService);
        when(locationService.getLocationByUuid("loginLocationUuid")).thenReturn(loginLocation);

        HashMap<String, String> facilityVisitLocation =
                bahmniVisitLocationController.getFacilityVisitLocationInfo("loginLocationUuid");

        assertEquals("facility", facilityVisitLocation.get("uuid"));
        assertEquals("Facility", facilityVisitLocation.get("name"));
    }

    @Test(expected = APIAuthenticationException.class)
    public void shouldNotReturnFacilityLocationWithoutGetVisitsPrivilege() {
        contextMockedStatic.when(() -> Context.hasPrivilege(anyString())).thenReturn(false);

        bahmniVisitLocationController.getFacilityVisitLocationInfo("loginLocationUuid");
    }

    private static Location location(String uuid, String name) {
        Location location = new Location();
        location.setUuid(uuid);
        location.setName(name);
        return location;
    }
}
