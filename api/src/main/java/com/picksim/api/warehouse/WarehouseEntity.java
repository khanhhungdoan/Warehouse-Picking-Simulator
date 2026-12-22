package com.picksim.api.warehouse;

import com.picksim.engine.model.Warehouse;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Database row for a warehouse. Kept apart from the engine's Warehouse so the engine has no JPA in it. */
@Entity
@Table(name = "warehouse")
public class WarehouseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String name;
    private int aisles;
    private int baysPerAisle;
    private double aisleSpacingMetres;
    private double baySpacingMetres;

    protected WarehouseEntity() {
        // Required by JPA.
    }

    WarehouseEntity(String name, int aisles, int baysPerAisle, double aisleSpacingMetres, double baySpacingMetres) {
        this.name = name;
        this.aisles = aisles;
        this.baysPerAisle = baysPerAisle;
        this.aisleSpacingMetres = aisleSpacingMetres;
        this.baySpacingMetres = baySpacingMetres;
    }

    public Warehouse toDomain() {
        return new Warehouse(aisles, baysPerAisle, aisleSpacingMetres, baySpacingMetres);
    }

    public Long getId() {
        return id;
    }

    String getName() {
        return name;
    }
}
