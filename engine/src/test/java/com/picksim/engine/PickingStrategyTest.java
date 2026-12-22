package com.picksim.engine;

import com.picksim.engine.model.Location;
import com.picksim.engine.model.Warehouse;
import com.picksim.engine.simulation.OrderGenerator;
import com.picksim.engine.strategy.MidpointStrategy;
import com.picksim.engine.strategy.NearestFirstStrategy;
import com.picksim.engine.strategy.PickingStrategy;
import com.picksim.engine.strategy.SShapeStrategy;
import com.picksim.engine.strategy.StrategyType;
import com.picksim.engine.strategy.TwoOptStrategy;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class PickingStrategyTest {

    private final Warehouse warehouse = new Warehouse(6, 12, 5, 1);

    @ParameterizedTest
    @EnumSource(StrategyType.class)
    void everyStrategyVisitsEachStopExactlyOnce(StrategyType type) {
        for (Collection<Location> stops : randomStops(50, 12)) {
            assertThat(type.create().planRoute(warehouse, stops)).containsExactlyInAnyOrderElementsOf(stops);
        }
    }

    @ParameterizedTest
    @EnumSource(StrategyType.class)
    void everyStrategyHandlesNoStopsAndOneStop(StrategyType type) {
        Location only = new Location(3, 7);

        assertThat(type.create().planRoute(warehouse, List.of())).isEmpty();
        assertThat(type.create().planRoute(warehouse, List.of(only))).containsExactly(only);
    }

    @Test
    void nearestFirstGoesToTheClosestRemainingStop() {
        Location near = new Location(0, 2);
        Location middle = new Location(0, 6);
        Location far = new Location(3, 6);

        assertThat(new NearestFirstStrategy().planRoute(warehouse, List.of(far, middle, near)))
                .containsExactly(near, middle, far);
    }

    @Test
    void sShapeAlternatesDirectionBetweenAisles() {
        List<Location> stops = List.of(new Location(2, 3), new Location(2, 9), new Location(0, 8), new Location(0, 1));

        assertThat(new SShapeStrategy().planRoute(warehouse, stops)).containsExactly(
                new Location(0, 1), new Location(0, 8), new Location(2, 9), new Location(2, 3));
    }

    @Test
    void midpointPicksFrontHalvesOnTheWayOutAndBackHalvesOnTheWayBack() {
        // 12 bays, so the midpoint is bay 6.
        List<Location> stops = List.of(
                new Location(0, 10), new Location(0, 2),
                new Location(2, 3), new Location(2, 11),
                new Location(3, 9), new Location(3, 5),
                new Location(5, 7));

        assertThat(new MidpointStrategy().planRoute(warehouse, stops)).containsExactly(
                new Location(0, 2), new Location(2, 3), new Location(3, 5),     // out: front halves
                new Location(5, 7),                                             // last aisle: all of it
                new Location(3, 9), new Location(2, 11), new Location(0, 10));  // back: back halves
    }

    @Test
    void midpointWithOneAisleWalksItFrontToBack() {
        List<Location> stops = List.of(new Location(4, 9), new Location(4, 1));

        assertThat(new MidpointStrategy().planRoute(warehouse, stops))
                .containsExactly(new Location(4, 1), new Location(4, 9));
    }

    @Test
    void twoOptIsNeverLongerThanTheRouteItStartsFrom() {
        for (PickingStrategy initial : List.of(new NearestFirstStrategy(), new SShapeStrategy())) {
            for (Collection<Location> stops : randomStops(100, 15)) {
                double before = warehouse.tripDistance(initial.planRoute(warehouse, stops));
                double after = warehouse.tripDistance(new TwoOptStrategy(initial).planRoute(warehouse, stops));
                assertThat(after).isLessThanOrEqualTo(before + 1e-6);
            }
        }
    }

    @Test
    void twoOptIsCloseToTheBestRouteOnSmallOrders() {
        double twoOptTotal = 0;
        double bestTotal = 0;
        for (Collection<Location> stops : randomStops(50, 6)) {
            double twoOpt = warehouse.tripDistance(StrategyType.TWO_OPT.create().planRoute(warehouse, stops));
            double best = shortestTripByTryingAll(new ArrayList<>(stops), 0);
            assertThat(twoOpt).isGreaterThanOrEqualTo(best - 1e-6);
            twoOptTotal += twoOpt;
            bestTotal += best;
        }
        assertThat(twoOptTotal / bestTotal).isCloseTo(1.0, within(0.05));
    }

    private List<Collection<Location>> randomStops(int count, int size) {
        List<Collection<Location>> result = new ArrayList<>();
        new OrderGenerator(warehouse).generate(7, count, size)
                .forEach(order -> result.add(order.unitsByLocation().keySet()));
        return result;
    }

    private double shortestTripByTryingAll(List<Location> stops, int fixed) {
        if (fixed == stops.size()) {
            return warehouse.tripDistance(stops);
        }
        double best = Double.POSITIVE_INFINITY;
        for (int i = fixed; i < stops.size(); i++) {
            Collections.swap(stops, fixed, i);
            best = Math.min(best, shortestTripByTryingAll(stops, fixed + 1));
            Collections.swap(stops, fixed, i);
        }
        return best;
    }
}
