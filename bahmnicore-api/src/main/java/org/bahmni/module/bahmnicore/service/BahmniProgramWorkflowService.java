package org.bahmni.module.bahmnicore.service;

import org.openmrs.Concept;
import org.openmrs.Encounter;
import org.openmrs.PatientProgram;
import org.openmrs.PatientState;
import org.openmrs.ProgramWorkflowState;
import org.openmrs.annotation.Authorized;
import org.openmrs.api.ProgramWorkflowService;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;
import java.util.Map;

public interface BahmniProgramWorkflowService extends ProgramWorkflowService {

    @Transactional(readOnly = true)
    @Authorized({"View Patient Programs"})
    Collection<Encounter> getEncountersByPatientProgramUuid(String patientProgramUuid);

    @Transactional(readOnly = true)
    @Authorized({"View Patient Programs"})
    List<ProgramWorkflowState> getAllowedStatesForProgram(PatientProgram program);

    @Transactional
    @Authorized({"Add Patient Programs", "Edit Patient Programs"})
    void saveStateTransitionReason(PatientState patientState, Concept reason);

    /**
     * The reasons given for the transitions of a program, by the uuid of the state each one created.
     */
    @Transactional(readOnly = true)
    @Authorized({"View Patient Programs"})
    Map<String, Concept> getStateTransitionReasons(PatientProgram patientProgram);
}
