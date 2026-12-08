package com.atlas.controller;

import com.atlas.dto.AllocationRequest;
import com.atlas.dto.AllocationResponse;
import com.atlas.dto.DemandStatsResponse;
import com.atlas.dto.ReorderThresholdRequest;
import com.atlas.dto.ReorderThresholdResponse;
import com.atlas.service.OptimizerService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/optimizer")
@RequiredArgsConstructor
public class OptimizerController {

    private final OptimizerService optimizerService;

    @PostMapping("/reorder-threshold")
    public ResponseEntity<ReorderThresholdResponse> calculateReorderThreshold(
            @Valid @RequestBody ReorderThresholdRequest request) {
        return ResponseEntity.ok(optimizerService.calculateReorderThreshold(request));
    }

    @PostMapping("/allocate")
    public ResponseEntity<AllocationResponse> optimizeAllocation(
            @Valid @RequestBody AllocationRequest request) {
        return ResponseEntity.ok(optimizerService.optimizeAllocation(request));
    }

    @GetMapping("/demand/{productId}")
    public ResponseEntity<DemandStatsResponse> getDemandStats(
            @PathVariable String productId,
            @RequestParam(value = "currentStock", required = false) Integer currentStock) {
        return ResponseEntity.ok(optimizerService.getDemandStats(productId, currentStock));
    }
}
