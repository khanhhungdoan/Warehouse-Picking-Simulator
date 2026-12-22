package com.picksim.api.simulation;

import com.picksim.engine.strategy.StrategyType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/** Run one strategy on orders that the caller supplies. */
record RunSimulationRequest(
        @NotNull Long warehouseId,
        @NotNull StrategyType strategy,
        @NotNull @Min(1) @Max(50) Integer pickers,
        @NotEmpty @Size(max = 500) List<@NotNull @Valid OrderRequest> orders) {

    record OrderRequest(@NotEmpty @Size(max = 50) List<@NotNull @Valid LineRequest> lines) {
    }

    /** Whether the shelf exists depends on the warehouse, so the service checks that. */
    record LineRequest(@NotNull Integer aisle, @NotNull Integer bay,
                       @NotNull @Min(1) @Max(1000) Integer quantity) {
    }
}
