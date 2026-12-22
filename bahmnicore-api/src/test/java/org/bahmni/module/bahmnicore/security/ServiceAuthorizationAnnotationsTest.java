package org.bahmni.module.bahmnicore.security;

import org.bahmni.module.bahmnicore.service.BahmniAddressHierarchyService;
import org.bahmni.module.bahmnicore.service.BahmniConceptService;
import org.bahmni.module.bahmnicore.service.BahmniDiagnosisService;
import org.bahmni.module.bahmnicore.service.BahmniDrugOrderService;
import org.bahmni.module.bahmnicore.service.BahmniEncounterMatchDecisionService;
import org.bahmni.module.bahmnicore.service.BahmniEncounterModifierService;
import org.bahmni.module.bahmnicore.service.BahmniObsService;
import org.bahmni.module.bahmnicore.forms2.service.BahmniFormDetailsService;
import org.bahmni.module.bahmnicore.service.BahmniOrderService;
import org.bahmni.module.bahmnicore.service.BahmniOrderSetService;
import org.bahmni.module.bahmnicore.service.BahmniVisitService;
import org.bahmni.module.bahmnicore.service.DiseaseTemplateService;
import org.bahmni.module.bahmnicore.service.FormDraftService;
import org.bahmni.module.bahmnicore.service.InventoryStockService;
import org.bahmni.module.bahmnicore.service.NoteService;
import org.bahmni.module.bahmnicore.service.OrderService;
import org.bahmni.module.bahmnicore.service.PatientDocumentService;
import org.bahmni.module.bahmnicore.service.impl.BahmniAddressHierarchyServiceImpl;
import org.bahmni.module.bahmnicore.service.impl.BahmniConceptServiceImpl;
import org.bahmni.module.bahmnicore.service.impl.BahmniDiagnosisServiceImpl;
import org.bahmni.module.bahmnicore.service.impl.BahmniDrugOrderServiceImpl;
import org.bahmni.module.bahmnicore.service.impl.BahmniEncounterMatchDecisionServiceImpl;
import org.bahmni.module.bahmnicore.service.impl.BahmniEncounterModifierServiceImpl;
import org.bahmni.module.bahmnicore.service.impl.BahmniObsServiceImpl;
import org.bahmni.module.bahmnicore.service.impl.BahmniOrderServiceImpl;
import org.bahmni.module.bahmnicore.service.impl.BahmniOrderSetServiceImpl;
import org.bahmni.module.bahmnicore.service.impl.BahmniVisitServiceImpl;
import org.bahmni.module.bahmnicore.service.impl.DiseaseTemplateServiceImpl;
import org.bahmni.module.bahmnicore.service.impl.FormDraftServiceImpl;
import org.bahmni.module.bahmnicore.service.impl.InventoryStockServiceImpl;
import org.bahmni.module.bahmnicore.service.impl.NoteServiceImpl;
import org.bahmni.module.bahmnicore.service.impl.OrderServiceImpl;
import org.bahmni.module.bahmnicore.service.impl.PatientDocumentServiceImpl;
import org.junit.Test;
import org.openmrs.annotation.Authorized;
import org.openmrs.module.bahmniemrapi.disposition.service.BahmniDispositionService;
import org.openmrs.module.bahmniemrapi.encountertransaction.service.BahmniEncounterTransactionService;
import org.openmrs.module.bahmniemrapi.laborder.service.LabOrderResultsService;
import org.openmrs.module.bahmniemrapi.laborder.service.LabOrderResultsServiceImpl;

import java.lang.reflect.Method;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * Verifies that the hardened services carry the expected {@link Authorized} annotations and that the
 * {@link AuthorizedServicePointcut} actually selects the component-scanned implementations.
 * <p>
 * Services declared as {@code TransactionProxyFactoryBean}s in moduleApplicationContext.xml are advised by the
 * {@code serviceInterceptors} list (which already contains OpenMRS' authorizationInterceptor) rather than by
 * this pointcut. That is asserted here so the wiring assumption is explicit.
 * <p>
 * {@link BahmniOrderServiceImpl} and {@link PatientDocumentServiceImpl} are component-scanned ({@code @Service});
 * the pointcut selects them. {@link BahmniOrderServiceImpl} is additionally exported through a
 * {@code TransactionProxyFactoryBean}, so the same annotation is enforced on the exported proxy too.
 */
public class ServiceAuthorizationAnnotationsTest {

    private final AuthorizedServicePointcut pointcut = new AuthorizedServicePointcut();

    @Test
    public void conceptServiceRequiresGetConcepts() {
        assertAllMethodsAuthorized(BahmniConceptService.class, PrivilegeConstants.GET_CONCEPTS);
    }

    @Test
    public void drugOrderServiceRequiresGetOrders() {
        assertAllMethodsAuthorized(BahmniDrugOrderService.class, PrivilegeConstants.GET_ORDERS);
    }

    @Test
    public void addressHierarchyServiceRequiresGetPatients() {
        assertAllMethodsAuthorized(BahmniAddressHierarchyService.class, PrivilegeConstants.GET_PATIENTS);
    }

    @Test
    public void dispositionServiceRequiresGetObs() {
        assertAllMethodsAuthorized(BahmniDispositionService.class, org.openmrs.util.PrivilegeConstants.GET_OBS);
    }

    @Test
    public void formDetailsServiceRequiresGetForms() {
        assertAllMethodsAuthorized(BahmniFormDetailsService.class, PrivilegeConstants.GET_FORMS);
    }

    @Test
    public void encounterTransactionServiceUsesThePrivilegeThatMatchesEachOperation() {
        assertPrivilege(BahmniEncounterTransactionService.class, "save", 1, org.openmrs.util.PrivilegeConstants.EDIT_ENCOUNTERS);
        assertPrivilege(BahmniEncounterTransactionService.class, "find", org.openmrs.util.PrivilegeConstants.GET_ENCOUNTERS);
        assertPrivilege(BahmniEncounterTransactionService.class, "delete", org.openmrs.util.PrivilegeConstants.EDIT_ENCOUNTERS);
        // The 4-arg overload is used by the CSV importer and by the 1-arg save internally, so it stays unannotated.
        assertNull(method(BahmniEncounterTransactionService.class, "save", 4).getAnnotation(Authorized.class));
    }

    @Test
    public void encounterMatchDecisionServiceRequiresGetEncounters() {
        assertAllMethodsAuthorized(BahmniEncounterMatchDecisionService.class, PrivilegeConstants.GET_ENCOUNTERS);
    }

    @Test
    public void encounterModifierServiceRequiresGetEncounters() {
        assertAllMethodsAuthorized(BahmniEncounterModifierService.class, PrivilegeConstants.GET_ENCOUNTERS);
    }

    @Test
    public void obsServiceRequiresGetObs() {
        assertAllMethodsAuthorized(BahmniObsService.class, PrivilegeConstants.GET_OBS);
    }

    @Test
    public void bahmniOrderServiceRequiresGetOrders() {
        assertAllMethodsAuthorized(BahmniOrderService.class, PrivilegeConstants.GET_ORDERS);
    }

    @Test
    public void orderSetServiceRequiresGetOrderSets() {
        assertAllMethodsAuthorized(BahmniOrderSetService.class, PrivilegeConstants.GET_ORDER_SETS);
    }

    @Test
    public void visitServiceRequiresGetVisits() {
        assertAllMethodsAuthorized(BahmniVisitService.class, PrivilegeConstants.GET_VISITS);
    }

    @Test
    public void diseaseTemplateServiceRequiresGetObs() {
        assertAllMethodsAuthorized(DiseaseTemplateService.class, PrivilegeConstants.GET_OBS);
    }

    @Test
    public void orderServiceRequiresGetOrders() {
        assertAllMethodsAuthorized(OrderService.class, PrivilegeConstants.GET_ORDERS);
    }

    @Test
    public void labOrderResultsServiceRequiresGetOrders() {
        assertAllMethodsAuthorized(LabOrderResultsService.class, org.openmrs.util.PrivilegeConstants.GET_ORDERS);
    }

    @Test
    public void inventoryStockServiceRequiresAuthentication() {
        assertAllMethodsAuthorized(InventoryStockService.class);
    }

    @Test
    public void noteServiceUsesThePrivilegeThatMatchesEachOperation() {
        assertPrivilege(NoteService.class, "getNotes", org.openmrs.util.PrivilegeConstants.GET_NOTE);
        assertPrivilege(NoteService.class, "createNote", org.openmrs.util.PrivilegeConstants.EDIT_NOTE);
        assertPrivilege(NoteService.class, "updateNote", org.openmrs.util.PrivilegeConstants.EDIT_NOTE);
        assertPrivilege(NoteService.class, "voidNote", org.openmrs.util.PrivilegeConstants.DELETE_NOTE);
        assertPrivilege(NoteService.class, "createNotes", org.openmrs.util.PrivilegeConstants.EDIT_NOTE);
        assertPrivilege(NoteService.class, "getNoteType", org.openmrs.util.PrivilegeConstants.GET_NOTE);
        assertPrivilege(NoteService.class, "getNote", org.openmrs.util.PrivilegeConstants.GET_NOTE);
        assertPrivilege(NoteService.class, "getNoteById", org.openmrs.util.PrivilegeConstants.GET_NOTE);
        assertPrivilege(NoteService.class, "getNoteByUuid", org.openmrs.util.PrivilegeConstants.GET_NOTE);
    }

    @Test
    public void formDraftServiceUsesFormEntryForWritesAndGetFormsForReads() {
        assertPrivilege(FormDraftService.class, "saveDraft", org.openmrs.util.PrivilegeConstants.FORM_ENTRY);
        assertPrivilege(FormDraftService.class, "getDraft", org.openmrs.util.PrivilegeConstants.GET_FORMS);
        assertPrivilege(FormDraftService.class, "discardDraft", org.openmrs.util.PrivilegeConstants.FORM_ENTRY);
        assertPrivilege(FormDraftService.class, "getFormData", org.openmrs.util.PrivilegeConstants.GET_FORMS);
        assertPrivilege(FormDraftService.class, "markDraftAsSaved", org.openmrs.util.PrivilegeConstants.FORM_ENTRY);
        assertPrivilege(FormDraftService.class, "discardAllDrafts", org.openmrs.util.PrivilegeConstants.EDIT_OBS);
        assertPrivilege(FormDraftService.class, "getDraftsByProvider", org.openmrs.util.PrivilegeConstants.GET_FORMS);
        assertPrivilege(FormDraftService.class, "deleteDraftsOlderThanRetentionPeriod", org.openmrs.util.PrivilegeConstants.EDIT_OBS);
    }

    @Test
    public void patientDocumentServiceUsesThePrivilegeThatMatchesEachOperation() {
        assertPrivilege(PatientDocumentService.class, "saveImage");
        assertPrivilege(PatientDocumentService.class, "saveDocument");
        assertPrivilege(PatientDocumentService.class, "retriveImage", PrivilegeConstants.GET_PATIENT_PHOTO);
        assertPrivilege(PatientDocumentService.class, "retriveImageWithoutDefault", PrivilegeConstants.GET_PATIENT_PHOTO);
        assertPrivilege(PatientDocumentService.class, "delete", PrivilegeConstants.DELETE_PATIENT_DOCUMENT_PRIVILEGE);
    }

    @Test
    public void diagnosisServiceUsesThePrivilegeThatMatchesEachOperation() {
        assertPrivilege(BahmniDiagnosisService.class, "delete", org.openmrs.util.PrivilegeConstants.DELETE_DIAGNOSES);
        assertPrivilege(BahmniDiagnosisService.class, "getBahmniDiagnosisByPatientAndVisit", org.openmrs.util.PrivilegeConstants.GET_DIAGNOSES);
        assertPrivilege(BahmniDiagnosisService.class, "getBahmniDiagnosisByPatientAndDate", org.openmrs.util.PrivilegeConstants.GET_DIAGNOSES);
        assertPrivilege(BahmniDiagnosisService.class, "isExternalTerminologyServerLookupNeeded", org.openmrs.util.PrivilegeConstants.GET_GLOBAL_PROPERTIES);
        assertPrivilege(BahmniDiagnosisService.class, "getDiagnosisSets", org.openmrs.util.PrivilegeConstants.GET_CONCEPTS);
        assertPrivilege(BahmniDiagnosisService.class, "getConceptSourcesForDiagnosisSearch", org.openmrs.util.PrivilegeConstants.GET_CONCEPT_SOURCES);
    }

    @Test
    public void pointcutSelectsComponentScannedServices() {
        assertTrue(pointcut.getClassFilter().matches(BahmniConceptServiceImpl.class));
        assertTrue(pointcut.getClassFilter().matches(BahmniDrugOrderServiceImpl.class));
        assertTrue(pointcut.getClassFilter().matches(BahmniAddressHierarchyServiceImpl.class));
        assertTrue(pointcut.getClassFilter().matches(BahmniEncounterModifierServiceImpl.class));
        assertTrue(pointcut.getClassFilter().matches(BahmniObsServiceImpl.class));
        assertTrue(pointcut.getClassFilter().matches(BahmniOrderServiceImpl.class));
        assertTrue(pointcut.getClassFilter().matches(BahmniOrderSetServiceImpl.class));
        assertTrue(pointcut.getClassFilter().matches(BahmniVisitServiceImpl.class));
        assertTrue(pointcut.getClassFilter().matches(DiseaseTemplateServiceImpl.class));
        assertTrue(pointcut.getClassFilter().matches(OrderServiceImpl.class));
        assertTrue(pointcut.getClassFilter().matches(PatientDocumentServiceImpl.class));
        // bahmni-emr-api lives outside bahmnicore-api; the pointcut is package-agnostic and must still select it.
        assertTrue(pointcut.getClassFilter().matches(LabOrderResultsServiceImpl.class));

        assertTrue(pointcut.matches(method(BahmniConceptService.class, "getConceptByName"), BahmniConceptServiceImpl.class));
        assertTrue(pointcut.matches(method(BahmniDrugOrderService.class, "getConfig"), BahmniDrugOrderServiceImpl.class));
        assertTrue(pointcut.matches(method(BahmniAddressHierarchyService.class, "getAddressHierarchyEntriesByUuid"), BahmniAddressHierarchyServiceImpl.class));
        assertTrue(pointcut.matches(method(BahmniEncounterModifierService.class, "getModifiedEncounter"), BahmniEncounterModifierServiceImpl.class));
        assertTrue(pointcut.matches(method(BahmniObsService.class, "getObsForPerson"), BahmniObsServiceImpl.class));
        assertTrue(pointcut.matches(method(BahmniOrderService.class, "getChildOrder"), BahmniOrderServiceImpl.class));
        assertTrue(pointcut.matches(method(BahmniOrderSetService.class, "getOrderSetByQuery"), BahmniOrderSetServiceImpl.class));
        assertTrue(pointcut.matches(method(BahmniVisitService.class, "getVisitSummary"), BahmniVisitServiceImpl.class));
        assertTrue(pointcut.matches(method(DiseaseTemplateService.class, "diseaseTemplateFor"), DiseaseTemplateServiceImpl.class));
        assertTrue(pointcut.matches(method(OrderService.class, "getOrderByUuid"), OrderServiceImpl.class));
        assertTrue(pointcut.matches(method(PatientDocumentService.class, "retriveImage"), PatientDocumentServiceImpl.class));
        assertTrue(pointcut.matches(method(LabOrderResultsService.class, "getAll"), LabOrderResultsServiceImpl.class));
        assertTrue(pointcut.matches(method(LabOrderResultsService.class, "getAllForConcepts"), LabOrderResultsServiceImpl.class));
    }

    @Test
    public void pointcutLeavesTransactionProxyFactoryBeanServicesToServiceInterceptors() {
        assertFalse(pointcut.getClassFilter().matches(BahmniDiagnosisServiceImpl.class));
        assertFalse(pointcut.getClassFilter().matches(BahmniEncounterMatchDecisionServiceImpl.class));
        assertFalse(pointcut.getClassFilter().matches(NoteServiceImpl.class));
        assertFalse(pointcut.getClassFilter().matches(FormDraftServiceImpl.class));
        assertFalse(pointcut.getClassFilter().matches(InventoryStockServiceImpl.class));
    }

    @Test
    public void pointcutMatchesWhenOnlyTheTargetImplementationDeclaresTheAnnotation() throws NoSuchMethodException {
        Method interfaceMethod = AnnotatedOnlyOnImplementation.class.getMethod("annotatedOnlyOnImplementation");
        assertFalse(interfaceMethod.isAnnotationPresent(Authorized.class));
        assertTrue(pointcut.matches(interfaceMethod, AnnotatedOnlyOnImplementationImpl.class));
    }

    @Test
    public void pointcutDoesNotMatchWithoutATargetClass() throws NoSuchMethodException {
        Method unannotatedMethod = Unannotated.class.getMethod("unannotated");
        assertFalse(pointcut.matches(unannotatedMethod, null));
    }

    private interface AnnotatedOnlyOnImplementation {
        void annotatedOnlyOnImplementation();
    }

    private static class AnnotatedOnlyOnImplementationImpl implements AnnotatedOnlyOnImplementation {
        @Override
        @Authorized(PrivilegeConstants.GET_VISITS)
        public void annotatedOnlyOnImplementation() {
        }
    }

    private interface Unannotated {
        void unannotated();
    }

    private static void assertAllMethodsAuthorized(Class<?> service, String... expectedPrivileges) {
        Method[] methods = service.getDeclaredMethods();
        assertTrue("expected at least one method on " + service.getSimpleName(), methods.length > 0);
        for (Method method : methods) {
            Authorized authorized = method.getAnnotation(Authorized.class);
            assertNotNull(method.getName() + " on " + service.getSimpleName() + " must be @Authorized", authorized);
            assertArrayEquals(method.getName() + " on " + service.getSimpleName(), expectedPrivileges, authorized.value());
        }
    }

    private static void assertPrivilege(Class<?> service, String methodName, String... expectedPrivileges) {
        Authorized authorized = method(service, methodName).getAnnotation(Authorized.class);
        assertNotNull(methodName + " on " + service.getSimpleName() + " must be @Authorized", authorized);
        assertArrayEquals(methodName + " on " + service.getSimpleName(), expectedPrivileges, authorized.value());
    }

    private static void assertPrivilege(Class<?> service, String methodName, int parameterCount, String... expectedPrivileges) {
        Authorized authorized = method(service, methodName, parameterCount).getAnnotation(Authorized.class);
        assertNotNull(methodName + " on " + service.getSimpleName() + " must be @Authorized", authorized);
        assertArrayEquals(methodName + " on " + service.getSimpleName(), expectedPrivileges, authorized.value());
    }

    private static Method method(Class<?> type, String name) {
        for (Method method : type.getDeclaredMethods()) {
            if (method.getName().equals(name)) {
                return method;
            }
        }
        throw new IllegalArgumentException("No method " + name + " on " + type.getSimpleName());
    }

    private static Method method(Class<?> type, String name, int parameterCount) {
        for (Method method : type.getDeclaredMethods()) {
            if (method.getName().equals(name) && method.getParameterCount() == parameterCount) {
                return method;
            }
        }
        throw new IllegalArgumentException("No method " + name + " with " + parameterCount + " parameters on " + type.getSimpleName());
    }
}
