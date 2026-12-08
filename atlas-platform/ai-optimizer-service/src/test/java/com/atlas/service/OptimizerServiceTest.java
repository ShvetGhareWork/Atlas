package com.atlas.service;

import com.atlas.dto.AllocationRequest;
import com.atlas.dto.AllocationResponse;
import com.atlas.dto.DemandStatsResponse;
import com.atlas.dto.ReorderThresholdRequest;
import com.atlas.dto.ReorderThresholdResponse;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OptimizerServiceTest {

    private final OptimizerService optimizerService = new OptimizerService();

    @Test
    void shouldCalculateReorderThresholdAndSafetyStock() {
        ReorderThresholdRequest req = new ReorderThresholdRequest("SKU-1", 10.0, 2.0, 4, 1.65);
        ReorderThresholdResponse resp = optimizerService.calculateReorderThreshold(req);

        assertEquals("SKU-1", resp.getProductId());
        assertEquals(7, resp.getSafetyStock());
        assertEquals(47, resp.getReorderPoint());
        assertTrue(resp.getRecommendedOrderQuantity() > 0);
    }

    @Test
    void shouldAllocateCheapestWarehousesFirst() {
        AllocationRequest req = new AllocationRequest(
                "SKU-1",
                15,
                List.of(
                        new AllocationRequest.WarehouseCandidate("WH-EXPENSIVE", 20, 10.0),
                        new AllocationRequest.WarehouseCandidate("WH-CHEAP", 10, 2.0),
                        new AllocationRequest.WarehouseCandidate("WH-MID", 10, 5.0)
                ));

        AllocationResponse resp = optimizerService.optimizeAllocation(req);
        assertTrue(resp.isFullyAllocated());
        assertEquals(15, resp.getAllocatedQuantity());
        assertEquals(45.0, resp.getTotalEstimatedCost());
        assertEquals("WH-CHEAP", resp.getAllocations().get(0).getWarehouseId());
        assertEquals(10, resp.getAllocations().get(0).getAllocatedUnits());
    }

    @Test
    void shouldReportPartialAllocationWhenStockInsufficient() {
        AllocationRequest req = new AllocationRequest(
                "SKU-1",
                25,
                List.of(new AllocationRequest.WarehouseCandidate("WH-1", 10, 3.0)));

        AllocationResponse resp = optimizerService.optimizeAllocation(req);
        assertFalse(resp.isFullyAllocated());
        assertEquals(10, resp.getAllocatedQuantity());
    }

    @Test
    void shouldTrackDemandAndEstimateStockout() {
        optimizerService.recordDemand("SKU-99", 10);
        optimizerService.recordDemand("SKU-99", 20);

        DemandStatsResponse stats = optimizerService.getDemandStats("SKU-99", 75);
        assertEquals(2L, stats.getTotalOrdersObserved());
        assertEquals(30L, stats.getTotalUnitsDemanded());
        assertEquals(15.0, stats.getAverageUnitsPerOrder());
        assertNotNull(stats.getEstimatedDaysUntilStockout());
        assertEquals(5.0, stats.getEstimatedDaysUntilStockout());
    }
}
