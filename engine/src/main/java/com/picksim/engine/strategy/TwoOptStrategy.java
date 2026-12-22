package com.picksim.engine.strategy;

import com.picksim.engine.model.Location;
import com.picksim.engine.model.Warehouse;

import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Takes the route of another strategy and improves it with 2-opt: reverse a section of the route
 * whenever that makes the trip shorter, until no reversal helps.
 *
 * <p>This is the decorator pattern: it is a strategy and it also wraps one. The result is never
 * longer than the wrapped route, but it is not guaranteed to be the shortest possible one.
 */
public final class TwoOptStrategy implements PickingStrategy {

    /** Ignore gains smaller than this, so rounding errors cannot keep the loop running. */
    private static final double MIN_GAIN_METRES = 1e-9;

    private final PickingStrategy initialStrategy;

    public TwoOptStrategy(PickingStrategy initialStrategy) {
        this.initialStrategy = Objects.requireNonNull(initialStrategy, "initialStrategy");
    }

    @Override
    public List<Location> planRoute(Warehouse warehouse, Collection<Location> stops) {
        List<Location> route = initialStrategy.planRoute(warehouse, stops);
        boolean improved = true;
        while (improved) {
            improved = false;
            for (int first = 0; first < route.size() - 1; first++) {
                for (int last = first + 1; last < route.size(); last++) {
                    if (gainFromReversing(warehouse, route, first, last) > MIN_GAIN_METRES) {
                        Collections.reverse(route.subList(first, last + 1));
                        improved = true;
                    }
                }
            }
        }
        return route;
    }

    /** Only the two connections at the edges of the section change, so only those are compared. */
    private static double gainFromReversing(Warehouse warehouse, List<Location> route, int first, int last) {
        Location before = first == 0 ? Warehouse.DEPOT : route.get(first - 1);
        Location after = last == route.size() - 1 ? Warehouse.DEPOT : route.get(last + 1);
        double current = warehouse.distance(before, route.get(first)) + warehouse.distance(route.get(last), after);
        double reversed = warehouse.distance(before, route.get(last)) + warehouse.distance(route.get(first), after);
        return current - reversed;
    }
}
