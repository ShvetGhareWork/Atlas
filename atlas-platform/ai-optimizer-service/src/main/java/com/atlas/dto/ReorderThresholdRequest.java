package com.atlas.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ReorderThresholdRequest {
    @NotBlank(message = "Product ID is required")
    private String productId;

    @Min(value = 0, message = "Average daily demand must be non-negative")
    private double averageDailyDemand;

    @Min(value = 0, message = "Demand standard deviation must be non-negative")
    private double demandStdDev;

    @Min(value = 1, message = "Lead time days must be at least 1")
    private int leadTimeDays;

    private double serviceLevelZScore = 1.65;
}
