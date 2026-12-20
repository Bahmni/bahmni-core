package org.openmrs.module.bahmniemrapi.disposition.service;

import org.openmrs.Visit;
import org.openmrs.annotation.Authorized;
import org.openmrs.module.bahmniemrapi.disposition.contract.BahmniDisposition;
import org.openmrs.util.PrivilegeConstants;

import java.util.List;
import java.util.Locale;

public interface BahmniDispositionService {

    @Authorized(PrivilegeConstants.GET_OBS)
    List<BahmniDisposition> getDispositionByVisitUuid(String visitUuid);

    @Authorized(PrivilegeConstants.GET_OBS)
    List<BahmniDisposition> getDispositionByVisits(List<Visit> visits);

    @Authorized(PrivilegeConstants.GET_OBS)
    List<BahmniDisposition> getDispositionByVisitUuid(String visitUuid , Locale locale);

    @Authorized(PrivilegeConstants.GET_OBS)
    List<BahmniDisposition> getDispositionByVisits(List<Visit> visits , Locale locale);

}
