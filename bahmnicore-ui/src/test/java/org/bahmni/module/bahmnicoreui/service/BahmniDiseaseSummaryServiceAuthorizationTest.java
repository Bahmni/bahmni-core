package org.bahmni.module.bahmnicoreui.service;

import org.bahmni.module.bahmnicore.security.PrivilegeConstants;
import org.junit.Test;
import org.openmrs.annotation.Authorized;

import java.lang.reflect.Method;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/**
 * The disease summary is exposed through BahmniDiseaseSummaryController. The Get Observations check lives on the
 * service so that every caller is covered, not only the REST controller.
 */
public class BahmniDiseaseSummaryServiceAuthorizationTest {

    @Test
    public void diseaseSummaryServiceRequiresGetObs() {
        Method[] methods = BahmniDiseaseSummaryService.class.getDeclaredMethods();
        assertTrue("expected at least one method on BahmniDiseaseSummaryService", methods.length > 0);

        for (Method method : methods) {
            Authorized authorized = method.getAnnotation(Authorized.class);
            assertNotNull(method.getName() + " must be @Authorized", authorized);
            assertArrayEquals(method.getName(), new String[]{PrivilegeConstants.GET_OBS}, authorized.value());
        }
    }
}
