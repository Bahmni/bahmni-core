package org.bahmni.module.bahmnicore.service;

import org.bahmni.module.bahmnicore.security.PrivilegeConstants;
import org.openmrs.annotation.Authorized;
import org.springframework.http.ResponseEntity;

public interface PatientDocumentService {
    @Authorized
    public void saveImage(String patientIdentifier, String image);

    @Authorized
    public String saveDocument(Integer patientId, String encounterTypeName, String content, String format, String fileType,  String fileName);

    @Authorized(PrivilegeConstants.GET_PATIENT_PHOTO)
    public ResponseEntity<Object> retriveImage(String patientUuid);

    @Authorized(PrivilegeConstants.GET_PATIENT_PHOTO)
    public ResponseEntity<Object> retriveImageWithoutDefault(String patientUuid);

    @Authorized(PrivilegeConstants.DELETE_PATIENT_DOCUMENT_PRIVILEGE)
    void delete(String fileName);
}
