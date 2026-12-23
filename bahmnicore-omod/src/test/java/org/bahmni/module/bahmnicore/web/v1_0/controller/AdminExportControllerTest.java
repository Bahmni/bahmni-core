package org.bahmni.module.bahmnicore.web.v1_0.controller;

import org.bahmni.module.admin.csv.exporter.ConceptSetExporter;
import org.bahmni.module.admin.csv.models.ConceptRows;
import org.junit.Before;
import org.junit.Test;
import org.mockito.Mock;
import org.openmrs.api.APIAuthenticationException;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.fail;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.MockitoAnnotations.initMocks;

/**
 * The privilege check is enforced by {@link ConceptSetExporter#exportConcepts(String)}; this controller only has to
 * let its {@link APIAuthenticationException} through instead of swallowing it.
 */
public class AdminExportControllerTest {

    @Mock
    private ConceptSetExporter conceptSetExporter;

    private AdminExportController controller;

    @Before
    public void setUp() {
        initMocks(this);
        controller = new AdminExportController();
        ReflectionTestUtils.setField(controller, "conceptSetExporter", conceptSetExporter);
    }

    @Test
    public void shouldExportTheConceptSetWhenTheExporterAllowsIt() throws Exception {
        when(conceptSetExporter.exportConcepts("Radiology")).thenReturn(new ConceptRows());
        MockHttpServletResponse response = new MockHttpServletResponse();

        controller.export(response, "Radiology");

        verify(conceptSetExporter).exportConcepts("Radiology");
        assertEquals("application/zip", response.getContentType());
        assertEquals("attachment; filename=\"Radiology.zip\"", response.getHeader("Content-Disposition"));
    }

    @Test
    public void shouldNotReflectHeaderBreakingCharactersFromTheConceptName() throws Exception {
        String conceptName = "Radiology\"\r\nSet-Cookie: session=stolen";
        when(conceptSetExporter.exportConcepts(conceptName)).thenReturn(new ConceptRows());
        MockHttpServletResponse response = new MockHttpServletResponse();

        controller.export(response, conceptName);

        assertEquals("attachment; filename=\"Radiology___Set-Cookie_ session_stolen.zip\"",
                response.getHeader("Content-Disposition"));
        assertNull(response.getHeader("Set-Cookie"));
    }

    @Test
    public void shouldPropagateTheAuthorizationFailureFromTheExporter() throws Exception {
        when(conceptSetExporter.exportConcepts("Radiology"))
                .thenThrow(new APIAuthenticationException("Privileges required: Get Concepts"));
        MockHttpServletResponse response = new MockHttpServletResponse();

        try {
            controller.export(response, "Radiology");
            fail("expected APIAuthenticationException");
        } catch (APIAuthenticationException expected) {
            // refused as intended, not swallowed into an empty 200
        }

        assertNull(response.getContentType());
        assertNull(response.getHeader("Content-Disposition"));
    }
}
