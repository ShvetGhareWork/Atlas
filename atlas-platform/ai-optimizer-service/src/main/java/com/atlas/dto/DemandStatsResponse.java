package com.atlas.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class DemandStatsResponse {
    private String productId;
    private long totalOrdersObserved;
    private long totalUnitsDemanded;
    private double averageUnitsPerOrder;
    private Double estimatedDaysUntilStockout;
}
