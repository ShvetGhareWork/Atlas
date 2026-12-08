package com.atlas.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ReorderThresholdResponse {
    private String productId;
    private int safetyStock;
    private int reorderPoint;
    private int recommendedOrderQuantity;
}
