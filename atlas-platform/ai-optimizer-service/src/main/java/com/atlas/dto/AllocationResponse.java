package com.atlas.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class AllocationResponse {
    private String productId;
    private boolean fullyAllocated;
    private int allocatedQuantity;
    private double totalEstimatedCost;
    private List<WarehouseAllocation> allocations;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class WarehouseAllocation {
        private String warehouseId;
        private int allocatedUnits;
        private double estimatedCost;
    }
}
