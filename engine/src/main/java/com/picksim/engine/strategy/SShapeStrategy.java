package com.picksim.engine.strategy;

import com.picksim.engine.model.Location;
import com.picksim.engine.model.Warehouse;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.SortedMap;
import java.util.TreeMap;

/**
 * Snake through the aisles that contain stops: up the first, down the next, and so on.
 * Easy for people to follow, because each aisle is visited once.
 */
public final class SShapeStrategy implements PickingStrategy {

    @Override
    public List<Location> planRoute(Warehouse warehouse, Collection<Location> stops) {
        SortedMap<Integer, List<Location>> stopsByAisle = new TreeMap<>();
        for (Location stop : stops) {
            stopsByAisle.computeIfAbsent(stop.aisle(), aisle -> new ArrayList<>()).add(stop);
        }

        List<Location> route = new ArrayList<>(stops.size());
        boolean walkingToBack = true;
        for (List<Location> aisleStops : stopsByAisle.values()) {
            Comparator<Location> byBay = Comparator.comparingInt(Location::bay);
            aisleStops.sort(walkingToBack ? byBay : byBay.reversed());
            route.addAll(aisleStops);
            walkingToBack = !walkingToBack;
        }
        return route;
    }
}
