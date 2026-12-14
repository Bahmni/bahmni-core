package org.bahmni.module.obsrelationship.api;

import org.junit.Test;
import org.openmrs.annotation.Authorized;
import org.openmrs.util.PrivilegeConstants;

import java.lang.reflect.Method;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertNotNull;

/**
 * The observation relationship lookup is exposed through ObsRelationshipController. The Get Observations check
 * lives on the service so that every caller is covered, not only the REST controller.
 */
public class ObsRelationServiceAuthorizationTest {

    @Test
    public void getObsRelationshipsByTargetObsUuidRequiresGetObs() {
        Authorized authorized = method(ObsRelationService.class, "getObsRelationshipsByTargetObsUuid")
                .getAnnotation(Authorized.class);

        assertNotNull("getObsRelationshipsByTargetObsUuid must be @Authorized", authorized);
        assertArrayEquals(new String[]{PrivilegeConstants.GET_OBS}, authorized.value());
    }

    private static Method method(Class<?> type, String name) {
        for (Method method : type.getDeclaredMethods()) {
            if (method.getName().equals(name)) {
                return method;
            }
        }
        throw new IllegalArgumentException("No method " + name + " on " + type.getSimpleName());
    }
}
