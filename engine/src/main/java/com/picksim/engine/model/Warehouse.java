package com.picksim.engine.model;

import java.util.List;

/**
 * Parallel aisles joined by a cross-aisle at the front and one at the back.
 * The depot, where every trip starts and ends, is at the front of aisle 0.
 *
 * <pre>
 *   back   ----------------
 *            |   |   |   |
 *            |   |   |   |     bays 1..baysPerAisle
 *            |   |   |   |
 *   front  D---------------    bay 0
 * </pre>
 */
public record Warehouse(int aisles, int baysPerAisle, double aisleSpacingMetres, double baySpacingMetres) {

    public static final Location DEPOT = new Location(0, 0);

    public Warehouse {
        if (aisles < 1 || baysPerAisle < 1) {
            throw new IllegalArgumentException("a warehouse needs at least one aisle and one bay");
        }
        if (!(aisleSpacingMetres > 0) || !(baySpacingMetres > 0)) {
            throw new IllegalArgumentException("spacings must be positive");
        }
    }

    public Item itemAt(int aisle, int bay) {
        Location location = new Location(aisle, bay);
        if (!contains(location)) {
            throw new IllegalArgumentException("no shelf at aisle " + aisle + ", bay " + bay);
        }
        return new Item("A%02d-B%03d".formatted(aisle, bay), location);
    }

    public boolean contains(Location location) {
        return location.aisle() >= 0 && location.aisle() < aisles
                && location.bay() >= 1 && location.bay() <= baysPerAisle;
    }

    /** Shortest walking distance. Pickers cannot walk through shelves, so this is not a straight line. */
    public double distance(Location from, Location to) {
        if (from.aisle() == to.aisle()) {
            return Math.abs(from.bay() - to.bay()) * baySpacingMetres;
        }
        AisleEnd end = bestEndBetween(from, to);
        return distanceToEnd(from, end) + distanceAcross(from, to) + distanceToEnd(to, end);
    }

    /** The cross-aisle that gives the shorter walk between two different aisles. */
    public AisleEnd bestEndBetween(Location from, Location to) {
        double viaFront = distanceToEnd(from, AisleEnd.FRONT) + distanceToEnd(to, AisleEnd.FRONT);
        double viaBack = distanceToEnd(from, AisleEnd.BACK) + distanceToEnd(to, AisleEnd.BACK);
        return viaFront <= viaBack ? AisleEnd.FRONT : AisleEnd.BACK;
    }

    public double distanceToEnd(Location location, AisleEnd end) {
        int bays = end == AisleEnd.FRONT ? location.bay() : baysPerAisle + 1 - location.bay();
        return bays * baySpacingMetres;
    }

    public double distanceAcross(Location from, Location to) {
        return Math.abs(from.aisle() - to.aisle()) * aisleSpacingMetres;
    }

    /** Length of a full trip: depot, every stop in the given sequence, depot. */
    public double tripDistance(List<Location> stops) {
        double total = 0;
        Location current = DEPOT;
        for (Location stop : stops) {
            total += distance(current, stop);
            current = stop;
        }
        return total + distance(current, DEPOT);
    }
}
