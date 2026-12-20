package org.bahmni.module.bahmnicore.service;


import org.bahmni.module.bahmnicore.security.PrivilegeConstants;
import org.openmrs.OrderSet;
import org.openmrs.annotation.Authorized;

import java.util.List;

public interface BahmniOrderSetService {
    @Authorized(PrivilegeConstants.GET_ORDER_SETS)
    List<OrderSet> getOrderSetByQuery(String searchTerm);
}
