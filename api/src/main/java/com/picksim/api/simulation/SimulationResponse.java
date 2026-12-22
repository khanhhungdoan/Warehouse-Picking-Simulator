package com.picksim.api.simulation;

import com.picksim.engine.strategy.StrategyType;

import java.time.Instant;

record SimulationResponse(Long id, Long warehouseId, StrategyType strategy, int pickers, Long seed,
                          int ordersCompleted, int linesPicked, double makespanSeconds,
                          double totalDistanceMetres, double totalWaitSeconds, double linesPerHour,
                          String createdBy, Instant createdAt) {
}
