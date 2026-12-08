package com.atlas.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class AllocationRequest {
    @NotBlank(message = "Product ID is required")
    private String productId;

    @Min(value = 1, message = "Required quantity must be at least 1")
    private int requiredQuantity;

    @NotEmpty(message = "At least one warehouse candidate is required")
    @Valid
    private List<WarehouseCandidate> candidates;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class WarehouseCandidate {
        @NotBlank(message = "Warehouse ID is required")
        private String warehouseId;

        @Min(value = 0, message = "Available stock must be non-negative")
        private int availableStock;

        @Min(value = 0, message = "Unit shipping cost must be non-negative")
        private double unitShippingCost;
    }
}
