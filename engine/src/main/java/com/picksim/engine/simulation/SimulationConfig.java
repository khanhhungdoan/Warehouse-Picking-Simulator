package com.picksim.engine.simulation;

public record SimulationConfig(int pickers, double walkingSpeedMetresPerSecond, double secondsPerUnit) {

    public SimulationConfig {
        if (pickers < 1) {
            throw new IllegalArgumentException("at least one picker is needed");
        }
        if (!(walkingSpeedMetresPerSecond > 0) || !(secondsPerUnit >= 0)) {
            throw new IllegalArgumentException("speed must be positive and pick time cannot be negative");
        }
    }

    /** Assumed values, not measurements: 1 m/s walking and 5 seconds to pick one unit. */
    public static SimulationConfig withPickers(int pickers) {
        return new SimulationConfig(pickers, 1.0, 5.0);
    }
}
