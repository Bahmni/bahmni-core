package org.bahmni.module.admin.config;

import org.junit.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertEquals;

public class BahmniCoreModuleConfigTest {

    private final BahmniCoreModuleConfig config = new BahmniCoreModuleConfig();

    @Test
    public void reportsTheCoreModuleName() {
        assertEquals("core", config.getModuleName());
    }

    @Test
    public void exposesEveryPropertyTheCoreFrontendsRead() {
        List<String> expected = Arrays.asList(
                "bahmni.encounterType.default",
                "clinic.helpDeskNumber",
                "cdss.enable",
                "obs.conceptMappingsForOT",
                "drugOrder.drugOther",
                "concept.reasonForDeath",
                "bahmni.relationshipTypeMap",
                "bahmni.primaryIdentifierType",
                "bahmni.duplicateCheckExtensions.allowedDomains",
                "bahmni.encountersession.duration",
                "bahmni.formDraft.discardOnSave",
                "bahmni.forms.hyperlink.allowedDomains",
                "allergy.concept.noKnownAllergyUuid",
                "allergy.concept.otherNonCoded",
                "allergy.concept.severity.mild",
                "allergy.concept.severity.moderate",
                "allergy.concept.severity.severe",
                "fhir2Extension.telecomAttributeTypeMap");

        assertEquals(expected, config.getGlobalAppProperties());
    }
}
