package com.picksim.engine.simulation;

/**
 * @param makespanSeconds time from the start until the last picker is back at the depot
 * @param totalDistanceMetres distance walked by all pickers together
 * @param totalWaitSeconds time all pickers together spent waiting for an occupied aisle
 */
public record SimulationResult(int ordersCompleted, int linesPicked, double makespanSeconds,
                               double totalDistanceMetres, double totalWaitSeconds) {

    /** Throughput: order lines picked per hour by the whole team. */
    public double linesPerHour() {
        return linesPicked / makespanSeconds * 3600;
    }
}
