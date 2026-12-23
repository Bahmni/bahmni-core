package org.bahmni.module.bahmnicore.web.v1_0.controller.search;

import org.bahmni.module.bahmnicore.dao.PersonAttributeDao;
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

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.MockitoAnnotations.initMocks;

public class PersonAttributeSearchControllerTest {
	
	private PersonAttributeSearchController controller;
	
	@Mock
	PersonAttributeDao personAttributeDao;

	private MockedStatic<Context> contextMockedStatic;
	
	@Before
	public void init() {
		initMocks(this);
		// build the controller first: loading its class initialises logging, which must not see a mocked Context
		controller = new PersonAttributeSearchController(personAttributeDao);
		contextMockedStatic = Mockito.mockStatic(Context.class);
	}
	
	@After
	public void tearDown() {
		contextMockedStatic.close();
	}
	
	@Test
	public void shouldCallDaoToSearchForPatientAttributeValuesForCaste() {
		String query = "someCaste";
		String personAttribute = "caste";
		contextMockedStatic.when(() -> Context.hasPrivilege(PrivilegeConstants.GET_PATIENTS)).thenReturn(true);
		when(personAttributeDao.getUnique(personAttribute, query)).thenReturn(
		    new ResultList(Arrays.asList("blah1", "blah2", "blah3")));

		controller.search(personAttribute, query);

		verify(personAttributeDao).getUnique(personAttribute, query);
	}

	@Test
	public void shouldRefuseTheSearchWhenCallerLacksGetPatientsPrivilege() {
		contextMockedStatic.when(() -> Context.hasPrivilege(PrivilegeConstants.GET_PATIENTS)).thenReturn(false);

		try {
			controller.search("caste", "someCaste");
			org.junit.Assert.fail("expected APIAuthenticationException");
		}
		catch (APIAuthenticationException expected) {
			// refused as intended
		}
		
		verify(personAttributeDao, never()).getUnique(anyString(), anyString());
	}
	
}
