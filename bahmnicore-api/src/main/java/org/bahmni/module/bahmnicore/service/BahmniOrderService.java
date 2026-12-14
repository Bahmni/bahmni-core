package org.bahmni.module.bahmnicore.service;

import org.openmrs.Concept;
import org.openmrs.Order;
import org.openmrs.annotation.Authorized;
import org.openmrs.module.bahmniemrapi.order.contract.BahmniOrder;
import org.openmrs.util.PrivilegeConstants;

import java.util.List;

public interface BahmniOrderService{
    @Authorized(PrivilegeConstants.GET_ORDERS)
    List<BahmniOrder> ordersForOrderType(String patientUuid, List<Concept> concepts, Integer numberOfVisits, List<String> obsIgnoreList, String orderTypeUuid, Boolean includeObs, List<String> locationUuids);

    @Authorized(PrivilegeConstants.GET_ORDERS)
    List<BahmniOrder> ordersForOrderUuid(String patientUuid, List<Concept> concepts, List<String> obsIgnoreList, String orderUuid);

    @Authorized(PrivilegeConstants.GET_ORDERS)
    List<BahmniOrder> ordersForVisit(String visitUuid, String orderTypeUuid, List<String> conceptNames, List<Concept> obsIgnoreList);

    @Authorized(PrivilegeConstants.GET_ORDERS)
    Order getChildOrder(Order order);
}
