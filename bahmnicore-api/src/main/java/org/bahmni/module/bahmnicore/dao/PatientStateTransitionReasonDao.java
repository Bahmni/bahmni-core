package org.bahmni.module.bahmnicore.dao;

import org.bahmni.module.bahmnicore.model.PatientStateTransitionReason;
import org.openmrs.PatientProgram;

import java.util.List;

public interface PatientStateTransitionReasonDao {

    PatientStateTransitionReason save(PatientStateTransitionReason patientStateTransitionReason);

    List<PatientStateTransitionReason> getByPatientProgram(PatientProgram patientProgram);
}
