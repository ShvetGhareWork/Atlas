package com.atlas.common.events;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class StockAlertEvent {
    private String productId;
    private int currentQuantity;
    private int threshold;
    private String message;
}
