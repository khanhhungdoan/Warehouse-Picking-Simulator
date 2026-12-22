package com.picksim.api.warehouse;

import com.picksim.engine.model.Warehouse;

public record WarehouseResponse(Long id, String name, int aisles, int baysPerAisle,
                                double aisleSpacingMetres, double baySpacingMetres) {

    static WarehouseResponse from(WarehouseEntity entity) {
        Warehouse layout = entity.toDomain();
        return new WarehouseResponse(entity.getId(), entity.getName(), layout.aisles(), layout.baysPerAisle(),
                layout.aisleSpacingMetres(), layout.baySpacingMetres());
    }
}
