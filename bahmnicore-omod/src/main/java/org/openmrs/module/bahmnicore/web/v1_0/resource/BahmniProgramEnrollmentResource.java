package org.openmrs.module.bahmnicore.web.v1_0.resource;


import org.bahmni.module.bahmnicore.service.BahmniProgramWorkflowService;
import org.openmrs.Concept;
import org.openmrs.Patient;
import org.openmrs.PatientIdentifier;
import org.openmrs.PatientProgram;
import org.openmrs.PatientProgramAttribute;
import org.openmrs.Program;
import org.openmrs.ProgramWorkflowState;
import org.openmrs.api.PatientService;
import org.openmrs.api.context.Context;
import org.openmrs.module.episodes.Episode;
import org.openmrs.module.episodes.service.EpisodeService;
import org.openmrs.module.webservices.rest.web.RequestContext;
import org.openmrs.module.webservices.rest.web.RestConstants;
import org.openmrs.module.webservices.rest.web.annotation.PropertyGetter;
import org.openmrs.module.webservices.rest.web.annotation.PropertySetter;
import org.openmrs.module.webservices.rest.web.annotation.Resource;
import org.openmrs.module.webservices.rest.web.representation.DefaultRepresentation;
import org.openmrs.module.webservices.rest.web.representation.FullRepresentation;
import org.openmrs.module.webservices.rest.web.representation.Representation;
import org.openmrs.module.webservices.rest.web.resource.api.PageableResult;
import org.openmrs.module.webservices.rest.web.resource.impl.AlreadyPaged;
import org.openmrs.module.webservices.rest.web.resource.impl.DelegatingResourceDescription;
import org.openmrs.module.webservices.rest.web.resource.impl.EmptySearchResult;
import org.openmrs.module.webservices.rest.web.resource.impl.NeedsPaging;
import org.openmrs.module.webservices.rest.web.response.ResponseException;
import org.openmrs.module.webservices.rest.web.v1_0.resource.openmrs1_10.ProgramEnrollmentResource1_10;

import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.stream.Collectors;

@Resource(name = RestConstants.VERSION_1 + "/bahmniprogramenrollment", supportedClass = PatientProgram.class, supportedOpenmrsVersions = {"1.12.* - 2.*"}, order = 0)
public class BahmniProgramEnrollmentResource extends ProgramEnrollmentResource1_10 {

    @PropertySetter("attributes")
    public static void setAttributes(PatientProgram instance, List<PatientProgramAttribute> attrs) {
        for (PatientProgramAttribute attr : attrs) {
            instance.addAttribute(attr);
        }
    }

    @PropertyGetter("attributes")
    public static Collection<PatientProgramAttribute> getAttributes(PatientProgram instance) {
        return instance.getActiveAttributes();
    }

    private static final ThreadLocal<Concept> STATE_TRANSITION_REASON = new ThreadLocal<Concept>();

    @PropertySetter("stateTransitionReason")
    public static void setStateTransitionReason(PatientProgram instance, Concept reason) {
        STATE_TRANSITION_REASON.set(reason);
    }

    @PropertyGetter("stateTransitionReason")
    public static Concept getStateTransitionReason(PatientProgram instance) {
        return null;
    }

    @PropertyGetter("episodeUuid")
    public static String getEpisodeUuid(PatientProgram instance) {
        return getEpisodeUuidForPatientProgram(instance);
    }

    @PropertyGetter("allowedStates")
    public static List<ProgramWorkflowState> getAllowedStatesForProgram(PatientProgram program) {
        return Context.getService(BahmniProgramWorkflowService.class).getAllowedStatesForProgram(program);
    }

    @PropertyGetter("identifiers")
    public static List<PatientIdentifier> getIdentifiers(PatientProgram instance) {
        return instance.getPatient().getActiveIdentifiers().stream()
                .filter(id -> instance.equals(id.getPatientProgram()))
                .collect(Collectors.toList());
    }

    @Override
    public PatientProgram newDelegate() {
        return new PatientProgram();
    }

    @Override
    public DelegatingResourceDescription getRepresentationDescription(Representation rep) {
        DelegatingResourceDescription parentRep = super.getRepresentationDescription(rep);
        if (rep instanceof DefaultRepresentation) {
            parentRep.addProperty("attributes", Representation.REF);
            parentRep.addProperty("episodeUuid");
            parentRep.addProperty("allowedStates");
            parentRep.addProperty("identifiers", Representation.REF);
            return parentRep;
        } else if (rep instanceof FullRepresentation) {
            parentRep.addProperty("patient", Representation.FULL);
            parentRep.addProperty("attributes", Representation.DEFAULT);
            parentRep.addProperty("episodeUuid");
            parentRep.addProperty("allowedStates");
            parentRep.addProperty("identifiers", Representation.FULL);
            return parentRep;
        } else {
            return null;
        }
    }

    @Override
    public DelegatingResourceDescription getCreatableProperties() {
        DelegatingResourceDescription delegatingResourceDescription = super.getCreatableProperties();
        delegatingResourceDescription.addProperty("attributes");
        return delegatingResourceDescription;
    }

    @Override
    public DelegatingResourceDescription getUpdatableProperties() {
        DelegatingResourceDescription delegatingResourceDescription = super.getUpdatableProperties();
        delegatingResourceDescription.addProperty("attributes");
        delegatingResourceDescription.addProperty("voidReason");
        delegatingResourceDescription.addProperty("stateTransitionReason");
        return delegatingResourceDescription;
    }

    public PatientProgram getByUniqueId(String uniqueId) {
        return Context.getService(BahmniProgramWorkflowService.class).getPatientProgramByUuid(uniqueId);
    }

    protected void delete(PatientProgram delegate, String reason, RequestContext context) throws ResponseException {
        if (!delegate.isVoided().booleanValue()) {
            Context.getService(BahmniProgramWorkflowService.class).voidPatientProgram(delegate, reason);
        }
    }

    public void purge(PatientProgram delegate, RequestContext context) throws ResponseException {
        Context.getService(BahmniProgramWorkflowService.class).purgePatientProgram(delegate);
    }

    @Override
    public List<String> getPropertiesToExposeAsSubResources() {
        return Arrays.asList("attributes");
    }

    public PatientProgram save(PatientProgram delegate) {
        Concept stateTransitionReason = STATE_TRANSITION_REASON.get();
        STATE_TRANSITION_REASON.remove();
        return Context.getService(BahmniProgramWorkflowService.class).savePatientProgram(delegate, stateTransitionReason);
    }

    protected PageableResult doSearch(RequestContext context) {
        String patientUuid = context.getRequest().getParameter("patient");
        String patientProgramUuid = context.getRequest().getParameter("patientProgramUuid");
        if (patientProgramUuid != null) {
            return searchByProgramUuid(context, patientProgramUuid);
        } else if (patientUuid != null) {
            return searchByPatientUuid(context, patientUuid);
        } else {
            return super.doSearch(context);
        }
    }

    private PageableResult searchByPatientUuid(RequestContext context, String patientUuid) {
        PatientService patientService = Context.getPatientService();
        Patient patient = patientService.getPatientByUuid(patientUuid);
        if (patient == null) {
            return new EmptySearchResult();
        } else {
            List patientPrograms = Context.getService(BahmniProgramWorkflowService.class).getPatientPrograms(patient, (Program) null, (Date) null, (Date) null, (Date) null, (Date) null, context.getIncludeAll());
            return new NeedsPaging(patientPrograms, context);
        }
    }

    private PageableResult searchByProgramUuid(RequestContext context, String patientProgramUuid) {
        PatientProgram byUniqueId = getByUniqueId(patientProgramUuid);
        if (byUniqueId == null) {
            return new EmptySearchResult();
        } else {
            return new AlreadyPaged<>(context, Collections.singletonList(byUniqueId), false);
        }
    }

    private static String getEpisodeUuidForPatientProgram(PatientProgram patientProgram) {
        EpisodeService episodeService = Context.getService(EpisodeService.class);
        Episode episode = episodeService.getEpisodeForPatientProgram(patientProgram);
        if (episode == null)
            return null;
        return episode.getUuid();
    }
}
