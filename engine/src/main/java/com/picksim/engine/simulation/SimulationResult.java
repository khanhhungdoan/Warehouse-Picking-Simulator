package com.picksim.engine.simulation;

/**
 * @param makespanSeconds time from the start until the last picker is back at the depot
 * @param totalDistanceMetres distance walked by all pickers together
 * @param totalWaitSeconds time all pickers together spent waiting for an occupied aisle
 * @param aisleEntries how many times pickers entered an aisle, counting a second visit to the same aisle again
 */
public record SimulationResult(int ordersCompleted, int linesPicked, double makespanSeconds,
                               double totalDistanceMetres, double totalWaitSeconds, int aisleEntries) {

    /** Throughput: order lines picked per hour by the whole team. */
    public double linesPerHour() {
        return linesPicked / makespanSeconds * 3600;
    }

    /** Each entry is a chance to find the aisle occupied, so fewer entries means less waiting. */
    public double aisleEntriesPerOrder() {
        return (double) aisleEntries / ordersCompleted;
    }
}
