package org.bahmni.module.bahmnicore.service;

import org.bahmni.module.bahmnicore.contract.diseasetemplate.DiseaseTemplate;
import org.bahmni.module.bahmnicore.contract.diseasetemplate.DiseaseTemplatesConfig;
import org.bahmni.module.bahmnicore.security.PrivilegeConstants;
import org.openmrs.annotation.Authorized;

import java.util.List;

public interface DiseaseTemplateService {

    @Authorized(PrivilegeConstants.GET_OBS)
    List<DiseaseTemplate> allDiseaseTemplatesFor(DiseaseTemplatesConfig diseaseTemplatesConfig);

    @Authorized(PrivilegeConstants.GET_OBS)
    DiseaseTemplate diseaseTemplateFor(DiseaseTemplatesConfig diseaseTemplatesConfig);
}
