package com.atlas.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class InventoryCheckResponse {
    private String productId;
    private Integer quantity;
    private String warehouseId;
}
