package com.picksim.api.simulation;

import com.picksim.api.warehouse.WarehouseEntity;
import com.picksim.engine.simulation.SimulationResult;
import com.picksim.engine.strategy.StrategyType;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "simulation_run")
class SimulationRunEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private WarehouseEntity warehouse;
    @Enumerated(EnumType.STRING)
    private StrategyType strategy;
    private int pickers;
    private Long seed;
    private int ordersCompleted;
    private int linesPicked;
    private double makespanSeconds;
    private double totalDistanceMetres;
    private double totalWaitSeconds;
    private double linesPerHour;
    private String createdBy;
    private Instant createdAt;

    protected SimulationRunEntity() {
        // Required by JPA.
    }

    SimulationRunEntity(WarehouseEntity warehouse, StrategyType strategy, int pickers, Long seed,
                        SimulationResult result, String createdBy, Instant createdAt) {
        this.warehouse = warehouse;
        this.strategy = strategy;
        this.pickers = pickers;
        this.seed = seed;
        this.ordersCompleted = result.ordersCompleted();
        this.linesPicked = result.linesPicked();
        this.makespanSeconds = result.makespanSeconds();
        this.totalDistanceMetres = result.totalDistanceMetres();
        this.totalWaitSeconds = result.totalWaitSeconds();
        this.linesPerHour = result.linesPerHour();
        this.createdBy = createdBy;
        this.createdAt = createdAt;
    }

    SimulationResponse toResponse() {
        return new SimulationResponse(id, warehouse.getId(), strategy, pickers, seed, ordersCompleted, linesPicked,
                makespanSeconds, totalDistanceMetres, totalWaitSeconds, linesPerHour, createdBy, createdAt);
    }
}
