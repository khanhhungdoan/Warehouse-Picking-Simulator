package com.picksim.api.warehouse;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** The upper limits also protect the server: they cap how much work one simulation can cause. */
public record CreateWarehouseRequest(
        @NotBlank @Size(max = 100) String name,
        @NotNull @Min(1) @Max(50) Integer aisles,
        @NotNull @Min(1) @Max(100) Integer baysPerAisle,
        @NotNull @DecimalMin("0.5") @DecimalMax("50") Double aisleSpacingMetres,
        @NotNull @DecimalMin("0.1") @DecimalMax("10") Double baySpacingMetres) {
}
