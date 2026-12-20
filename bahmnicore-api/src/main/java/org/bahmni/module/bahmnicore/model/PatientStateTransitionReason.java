package org.bahmni.module.bahmnicore.model;

import org.openmrs.Concept;
import org.openmrs.PatientState;

/**
 * Why a patient program moved to a state: the reason given for the transition that created the
 * {@link PatientState}. Nothing manages these reasons yet, so this is a plain row with no uuid, audit or
 * void columns.
 */
public class PatientStateTransitionReason {

    private Integer id;

    private PatientState patientState;

    private Concept reason;

    public PatientStateTransitionReason() {
    }

    public PatientStateTransitionReason(PatientState patientState, Concept reason) {
        this.patientState = patientState;
        this.reason = reason;
    }

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public PatientState getPatientState() {
        return patientState;
    }

    public void setPatientState(PatientState patientState) {
        this.patientState = patientState;
    }

    public Concept getReason() {
        return reason;
    }

    public void setReason(Concept reason) {
        this.reason = reason;
    }
}
