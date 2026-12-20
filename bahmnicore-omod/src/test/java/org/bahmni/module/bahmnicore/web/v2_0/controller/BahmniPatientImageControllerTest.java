package org.bahmni.module.bahmnicore.web.v2_0.controller;

import org.bahmni.module.bahmnicore.service.PatientDocumentService;
import org.junit.Before;
import org.junit.Test;
import org.mockito.Mock;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import static org.junit.Assert.assertEquals;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.MockitoAnnotations.initMocks;

public class BahmniPatientImageControllerTest {

    @Mock
    private PatientDocumentService patientDocumentService;

    private BahmniPatientImageController bahmniPatientImageController;

    @Before
    public void setUp() {
        initMocks(this);
        bahmniPatientImageController = new BahmniPatientImageController(patientDocumentService);
    }

    @Test
    public void shouldRetrieveImageWithoutDefault() {
        when(patientDocumentService.retriveImageWithoutDefault(anyString())).thenReturn(new ResponseEntity<Object>(new Object(), HttpStatus.OK));
        String patientUuid = "patientUuid";

        ResponseEntity<Object> responseEntity = bahmniPatientImageController.getImage(patientUuid);

        verify(patientDocumentService).retriveImageWithoutDefault(patientUuid);
        assertEquals(HttpStatus.OK, responseEntity.getStatusCode());
    }

    @Test
    public void shouldReturnNotFoundWhenPatientImageDoesNotExist() {
        when(patientDocumentService.retriveImageWithoutDefault(anyString())).thenReturn(new ResponseEntity<Object>(new Object(), HttpStatus.NOT_FOUND));
        String patientUuid = "patientUuid";

        ResponseEntity<Object> responseEntity = bahmniPatientImageController.getImage(patientUuid);

        verify(patientDocumentService).retriveImageWithoutDefault(patientUuid);
        assertEquals(HttpStatus.NOT_FOUND, responseEntity.getStatusCode());
    }
}
