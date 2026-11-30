package org.bahmni.module.bahmnicore.model;

import org.openmrs.BaseOpenmrsData;
import org.openmrs.Concept;
import org.openmrs.PatientState;

public class PatientStateTransitionReason extends BaseOpenmrsData {

    private Integer id;

    private PatientState patientState;

    private Concept reason;

    public PatientStateTransitionReason() {
        super();
        setVoided(false);
    }

    public PatientStateTransitionReason(PatientState patientState, Concept reason) {
        this();
        this.patientState = patientState;
        this.reason = reason;
    }

    @Override
    public Integer getId() {
        return id;
    }

    @Override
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
