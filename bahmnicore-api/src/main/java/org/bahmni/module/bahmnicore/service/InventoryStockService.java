package org.bahmni.module.bahmnicore.service;

import org.bahmni.module.bahmnicore.contract.stock.AvailableStockResponse;
import org.openmrs.annotation.Authorized;

public interface InventoryStockService {
    @Authorized
    AvailableStockResponse getAvailableStocksFromInventory(String productUuid, String locationUuid);
}
