package com.picksim.engine.simulation;

import com.picksim.engine.model.Location;

import java.util.ArrayList;
import java.util.List;

/** Consecutive stops in one aisle. The picker occupies the aisle for the whole visit. */
record AisleVisit(int aisle, List<Location> stops) {

    Location firstStop() {
        return stops.getFirst();
    }

    Location lastStop() {
        return stops.getLast();
    }

    static List<AisleVisit> split(List<Location> route) {
        List<AisleVisit> visits = new ArrayList<>();
        for (Location stop : route) {
            if (visits.isEmpty() || visits.getLast().aisle() != stop.aisle()) {
                visits.add(new AisleVisit(stop.aisle(), new ArrayList<>()));
            }
            visits.getLast().stops().add(stop);
        }
        return visits;
    }
}
