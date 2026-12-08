package com.atlas.service;

import com.atlas.dto.AllocationRequest;
import com.atlas.dto.AllocationResponse;
import com.atlas.dto.DemandStatsResponse;
import com.atlas.dto.ReorderThresholdRequest;
import com.atlas.dto.ReorderThresholdResponse;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

@Service
public class OptimizerService {

    private static final class DemandAccumulator {
        private final AtomicLong orders = new AtomicLong(0);
        private final AtomicLong units = new AtomicLong(0);

        void record(int quantity) {
            orders.incrementAndGet();
            units.addAndGet(quantity);
        }
    }

    private final ConcurrentHashMap<String, DemandAccumulator> demandHistory = new ConcurrentHashMap<>();

    public ReorderThresholdResponse calculateReorderThreshold(ReorderThresholdRequest request) {
        double safetyStockRaw = request.getServiceLevelZScore()
                * request.getDemandStdDev()
                * Math.sqrt(request.getLeadTimeDays());
        int safetyStock = (int) Math.ceil(safetyStockRaw);
        int leadTimeDemand = (int) Math.ceil(request.getAverageDailyDemand() * request.getLeadTimeDays());
        int reorderPoint = leadTimeDemand + safetyStock;
        int recommendedOrderQuantity = Math.max(1, (int) Math.ceil(request.getAverageDailyDemand() * 14) + safetyStock);

        return new ReorderThresholdResponse(
                request.getProductId(),
                safetyStock,
                reorderPoint,
                recommendedOrderQuantity);
    }

    public AllocationResponse optimizeAllocation(AllocationRequest request) {
        List<AllocationRequest.WarehouseCandidate> sorted = request.getCandidates().stream()
                .sorted(Comparator.comparingDouble(AllocationRequest.WarehouseCandidate::getUnitShippingCost)
                        .thenComparing(Comparator.comparingInt(AllocationRequest.WarehouseCandidate::getAvailableStock).reversed()))
                .toList();

        int remaining = request.getRequiredQuantity();
        int totalAllocated = 0;
        double totalCost = 0.0;
        List<AllocationResponse.WarehouseAllocation> allocations = new ArrayList<>();

        for (AllocationRequest.WarehouseCandidate candidate : sorted) {
            if (remaining <= 0) {
                break;
            }
            if (candidate.getAvailableStock() <= 0) {
                continue;
            }
            int take = Math.min(remaining, candidate.getAvailableStock());
            double cost = take * candidate.getUnitShippingCost();
            allocations.add(new AllocationResponse.WarehouseAllocation(candidate.getWarehouseId(), take, cost));
            remaining -= take;
            totalAllocated += take;
            totalCost += cost;
        }

        return new AllocationResponse(
                request.getProductId(),
                remaining == 0,
                totalAllocated,
                totalCost,
                allocations);
    }

    public void recordDemand(String productId, int quantity) {
        if (productId == null || productId.isBlank() || quantity <= 0) {
            return;
        }
        demandHistory.computeIfAbsent(productId.trim().toUpperCase(), k -> new DemandAccumulator())
                .record(quantity);
    }

    public DemandStatsResponse getDemandStats(String productId, Integer currentStock) {
        DemandAccumulator acc = demandHistory.get(productId.trim().toUpperCase());
        long totalOrders = acc != null ? acc.orders.get() : 0L;
        long totalUnits = acc != null ? acc.units.get() : 0L;
        double avgPerOrder = totalOrders > 0 ? (double) totalUnits / totalOrders : 0.0;

        Double daysUntilStockout = null;
        if (currentStock != null && avgPerOrder > 0) {
            daysUntilStockout = currentStock / avgPerOrder;
        }

        return new DemandStatsResponse(productId, totalOrders, totalUnits, avgPerOrder, daysUntilStockout);
    }
}
