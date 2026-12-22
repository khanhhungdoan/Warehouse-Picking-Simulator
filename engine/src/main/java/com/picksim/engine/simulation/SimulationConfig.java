package com.picksim.engine.simulation;

/**
 * @param aisleCapacity how many pickers fit in one aisle at the same time; {@link #UNLIMITED} means no limit
 */
public record SimulationConfig(int pickers, double walkingSpeedMetresPerSecond, double secondsPerUnit,
                               int aisleCapacity) {

    public static final int UNLIMITED = Integer.MAX_VALUE;

    public SimulationConfig {
        if (pickers < 1) {
            throw new IllegalArgumentException("at least one picker is needed");
        }
        if (!(walkingSpeedMetresPerSecond > 0) || !(secondsPerUnit >= 0)) {
            throw new IllegalArgumentException("speed must be positive and pick time cannot be negative");
        }
        if (aisleCapacity < 1) {
            throw new IllegalArgumentException("an aisle must fit at least one picker");
        }
    }

    /** One picker per aisle, the strictest assumption. */
    public SimulationConfig(int pickers, double walkingSpeedMetresPerSecond, double secondsPerUnit) {
        this(pickers, walkingSpeedMetresPerSecond, secondsPerUnit, 1);
    }

    public SimulationConfig withAisleCapacity(int capacity) {
        return new SimulationConfig(pickers, walkingSpeedMetresPerSecond, secondsPerUnit, capacity);
    }

    /** Assumed values, not measurements: 1 m/s walking, 5 seconds to pick one unit, one picker per aisle. */
    public static SimulationConfig withPickers(int pickers) {
        return new SimulationConfig(pickers, 1.0, 5.0);
    }
}
