package org.bahmni.module.bahmnicore.service;

import org.bahmni.module.bahmnicore.security.PrivilegeConstants;
import org.openmrs.Order;
import org.openmrs.Patient;
import org.openmrs.Visit;
import org.openmrs.annotation.Authorized;

import java.util.List;

public interface OrderService {
    @Authorized(PrivilegeConstants.GET_ORDERS)
    List<Order> getPendingOrders(String patientUuid, String orderTypeUuid);

    @Authorized(PrivilegeConstants.GET_ORDERS)
    List<Order> getAllOrders(String patientUuid, String orderTypeUuid, Integer offset, Integer limit, List<String> locationUuids);

    @Authorized(PrivilegeConstants.GET_ORDERS)
    List<Visit> getVisitsWithOrders(Patient patient, String orderType, Boolean includeActiveVisit, Integer numberOfVisits);

    @Authorized(PrivilegeConstants.GET_ORDERS)
    List<Order> getAllOrdersForVisits(String patientUuid, String orderType, Integer numberOfVisits);

    @Authorized(PrivilegeConstants.GET_ORDERS)
    Order getOrderByUuid(String orderUuid);

    @Authorized(PrivilegeConstants.GET_ORDERS)
    List<Order> getAllOrdersForVisitUuid(String visitUuid, String orderTypeUuid);

    @Authorized(PrivilegeConstants.GET_ORDERS)
    Order getChildOrder(Order order);
}
