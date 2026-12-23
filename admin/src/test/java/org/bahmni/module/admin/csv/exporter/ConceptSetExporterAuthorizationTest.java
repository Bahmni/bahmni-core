package org.bahmni.module.admin.csv.exporter;

import org.junit.Test;
import org.openmrs.annotation.Authorized;
import org.openmrs.util.PrivilegeConstants;

import java.lang.reflect.Method;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertNotNull;

/**
 * The concept set export is exposed through AdminExportController. The privilege check lives on the exporter so that
 * every caller is covered, not only the REST controller.
 */
public class ConceptSetExporterAuthorizationTest {

    @Test
    public void exportConceptsRequiresGetConcepts() {
        Authorized authorized = method(ConceptSetExporter.class, "exportConcepts").getAnnotation(Authorized.class);

        assertNotNull("exportConcepts must be @Authorized", authorized);
        assertArrayEquals(new String[]{PrivilegeConstants.GET_CONCEPTS}, authorized.value());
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
