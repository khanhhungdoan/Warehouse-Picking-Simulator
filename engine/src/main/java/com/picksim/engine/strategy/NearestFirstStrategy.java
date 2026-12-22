package com.picksim.engine.strategy;

import com.picksim.engine.model.Location;
import com.picksim.engine.model.Warehouse;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;

/** Greedy baseline: always walk to the closest remaining stop. */
public final class NearestFirstStrategy implements PickingStrategy {

    @Override
    public List<Location> planRoute(Warehouse warehouse, Collection<Location> stops) {
        List<Location> remaining = new ArrayList<>(stops);
        List<Location> route = new ArrayList<>(stops.size());
        Location current = Warehouse.DEPOT;
        while (!remaining.isEmpty()) {
            Location from = current;
            // Ties are broken by position, so the route does not depend on input sequence.
            Location next = remaining.stream()
                    .min(Comparator.comparingDouble((Location stop) -> warehouse.distance(from, stop))
                            .thenComparingInt(Location::aisle)
                            .thenComparingInt(Location::bay))
                    .orElseThrow();
            remaining.remove(next);
            route.add(next);
            current = next;
        }
        return route;
    }
}
