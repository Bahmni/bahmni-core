package org.bahmni.module.bahmnicore.web.v1_0.controller.search;

import org.bahmni.module.bahmnicore.dao.PersonNameDao;
import org.bahmni.module.bahmnicore.model.ResultList;
import org.bahmni.module.bahmnicore.security.PrivilegeConstants;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.Mockito;
import org.openmrs.api.APIAuthenticationException;
import org.openmrs.api.context.Context;

import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.MockitoAnnotations.initMocks;

public class PersonNameSearchControllerTest {
	
	@Mock
	PersonNameDao lastNameList;
	
	private PersonNameSearchController controller;
	private MockedStatic<Context> contextMockedStatic;
	
	@Before
	public void setup() {
		initMocks(this);
		// build the controller first: loading its class initialises logging, which must not see a mocked Context
		controller = new PersonNameSearchController(lastNameList);
		contextMockedStatic = Mockito.mockStatic(Context.class);
	}
	
	@After
	public void tearDown() {
		contextMockedStatic.close();
	}
	
	@Test
	public void shouldCallDaoToSearchForPatientLastNames() {
		String query = "family";
		String key = "familyName";
		List<String> requiredResult = Arrays.asList("familyName1", "familyName2", "familyName3");
		contextMockedStatic.when(() -> Context.hasPrivilege(PrivilegeConstants.GET_PATIENTS)).thenReturn(true);
		when(lastNameList.getUnique(key, query)).thenReturn(new ResultList(requiredResult));

		ResultList resultList = controller.searchFor(query, key);

		verify(lastNameList).getUnique(key, query);
		assertEquals(requiredResult.size(), resultList.size());
		for (String name : requiredResult) {
			assertTrue(resultList.getResults().contains(name));
		}
	}

	@Test
	public void shouldRefuseTheSearchWhenCallerLacksGetPatientsPrivilege() {
		contextMockedStatic.when(() -> Context.hasPrivilege(PrivilegeConstants.GET_PATIENTS)).thenReturn(false);

		try {
			controller.searchFor("family", "familyName");
			org.junit.Assert.fail("expected APIAuthenticationException");
		}
		catch (APIAuthenticationException expected) {
			// refused as intended
		}

		verify(lastNameList, never()).getUnique(anyString(), anyString());
	}
}
