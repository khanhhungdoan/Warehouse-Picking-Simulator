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
 * Splits the aisles at their midpoint. Going out along the front, the picker takes the front
 * half of each aisle. The picker walks through the last aisle with stops, then takes the back
 * halves on the way back along the back.
 *
 * <p>Like S-shape, every picker moves in the same loop. Unlike S-shape, nobody walks the full
 * length of an aisle just to pick one item near the front.
 */
public final class MidpointStrategy implements PickingStrategy {

    private static final Comparator<Location> FRONT_TO_BACK = Comparator.comparingInt(Location::bay);

    @Override
    public List<Location> planRoute(Warehouse warehouse, Collection<Location> stops) {
        if (stops.isEmpty()) {
            return new ArrayList<>(); // Nothing to visit. The code below needs at least one aisle.
        }
        SortedMap<Integer, List<Location>> stopsByAisle = new TreeMap<>();
        for (Location stop : stops) {
            stopsByAisle.computeIfAbsent(stop.aisle(), aisle -> new ArrayList<>()).add(stop);
        }
        List<List<Location>> aisles = new ArrayList<>(stopsByAisle.values());
        aisles.forEach(aisleStops -> aisleStops.sort(FRONT_TO_BACK));

        List<Location> route = new ArrayList<>(stops.size());
        List<List<Location>> beforeLast = aisles.subList(0, aisles.size() - 1);
        int midpoint = (warehouse.baysPerAisle() + 1) / 2;

        // Out along the front: in each aisle before the last, the stops up to the midpoint.
        for (List<Location> aisleStops : beforeLast) {
            aisleStops.stream().filter(stop -> stop.bay() <= midpoint).forEach(route::add);
        }
        // Through the last aisle from front to back.
        route.addAll(aisles.getLast());
        // Back along the back: aisles in reverse, each from its back end towards the midpoint.
        for (List<Location> aisleStops : beforeLast.reversed()) {
            aisleStops.reversed().stream().filter(stop -> stop.bay() > midpoint).forEach(route::add);
        }
        return route;
    }
}
