package org.bahmni.module.bahmnicore.dao;

import org.bahmni.module.bahmnicore.model.PatientStateTransitionReason;
import org.openmrs.PatientProgram;

import java.util.List;

public interface PatientStateTransitionReasonDao {

    PatientStateTransitionReason save(PatientStateTransitionReason patientStateTransitionReason);

    /** The reasons given for the transitions of a program, one query for all of its states. */
    List<PatientStateTransitionReason> getByPatientProgram(PatientProgram patientProgram);
}
