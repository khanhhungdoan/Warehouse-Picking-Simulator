package com.picksim.api.simulation;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/** Run every strategy on the same generated orders. The same seed gives the same orders again. */
record CompareStrategiesRequest(
        @NotNull Long warehouseId,
        @NotNull @Min(1) @Max(50) Integer pickers,
        @NotNull Long seed,
        @NotNull @Min(1) @Max(500) Integer orderCount,
        @NotNull @Min(1) @Max(50) Integer linesPerOrder) {
}
