package com.picksim.engine.model;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

public record Order(String id, List<OrderLine> lines) {

    private static final Comparator<Location> BY_POSITION =
            Comparator.comparingInt(Location::aisle).thenComparingInt(Location::bay);

    public Order {
        lines = List.copyOf(lines);
        if (lines.isEmpty()) {
            throw new IllegalArgumentException("an order needs at least one line");
        }
    }

    /**
     * Units to pick at each location. Lines for the same location are merged into one stop.
     * The map is sorted, so the result never depends on hash order.
     */
    public Map<Location, Integer> unitsByLocation() {
        Map<Location, Integer> units = new TreeMap<>(BY_POSITION);
        for (OrderLine line : lines) {
            units.merge(line.item().location(), line.quantity(), Integer::sum);
        }
        return units;
    }
}
