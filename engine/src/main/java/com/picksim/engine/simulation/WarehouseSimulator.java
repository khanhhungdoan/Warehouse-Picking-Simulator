package com.picksim.engine.simulation;

import com.picksim.engine.model.AisleEnd;
import com.picksim.engine.model.Location;
import com.picksim.engine.model.Order;
import com.picksim.engine.model.Warehouse;
import com.picksim.engine.strategy.PickingStrategy;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Queue;

/**
 * Discrete-event simulation of a picking team: the clock jumps from one event to the next.
 *
 * <p>Each free picker takes the next order, plans a route with the strategy, walks it and returns
 * to the depot. An aisle holds a limited number of pickers (one by default). A picker leaves an aisle before asking for the
 * next one, so nobody holds one aisle while waiting for another and a deadlock cannot happen.
 */
public final class WarehouseSimulator {

    private final Warehouse warehouse;
    private final SimulationConfig config;

    public WarehouseSimulator(Warehouse warehouse, SimulationConfig config) {
        this.warehouse = Objects.requireNonNull(warehouse, "warehouse");
        this.config = Objects.requireNonNull(config, "config");
    }

    public SimulationResult run(List<Order> orders, PickingStrategy strategy) {
        if (orders.isEmpty()) {
            throw new IllegalArgumentException("at least one order is needed");
        }
        for (Order order : orders) {
            for (Location location : order.unitsByLocation().keySet()) {
                if (!warehouse.contains(location)) {
                    throw new IllegalArgumentException("order " + order.id() + " has a stop outside the warehouse");
                }
            }
        }
        return new Run(orders, strategy).execute();
    }

    /** State of a single run. A new object per run means runs cannot affect each other. */
    private final class Run {
        private final EventQueue events = new EventQueue();
        private final List<Aisle> aisles = new ArrayList<>();
        private final Queue<Order> openOrders;
        private final PickingStrategy strategy;
        private int ordersCompleted;
        private int linesPicked;
        private double totalDistance;
        private double totalWait;
        private int aisleEntries;

        Run(List<Order> orders, PickingStrategy strategy) {
            this.openOrders = new ArrayDeque<>(orders);
            this.strategy = strategy;
            for (int i = 0; i < warehouse.aisles(); i++) {
                aisles.add(new Aisle(config.aisleCapacity()));
            }
        }

        SimulationResult execute() {
            for (int i = 0; i < config.pickers(); i++) {
                startNextOrder();
            }
            events.runUntilEmpty();
            return new SimulationResult(ordersCompleted, linesPicked, events.now(), totalDistance, totalWait,
                    aisleEntries);
        }

        private void startNextOrder() {
            Order order = openOrders.poll();
            if (order == null) {
                return; // Nothing left, so this picker is finished.
            }
            Map<Location, Integer> units = order.unitsByLocation();
            List<Location> route = strategy.planRoute(warehouse, units.keySet());
            Trip trip = new Trip(order, units, AisleVisit.split(route));
            // The depot is at the front of aisle 0, so the first aisle is always entered from the front.
            Location firstStop = trip.visits.getFirst().firstStop();
            walk(warehouse.distanceAcross(Warehouse.DEPOT, firstStop), () -> requestAisle(trip, 0, AisleEnd.FRONT));
        }

        private void requestAisle(Trip trip, int visitIndex, AisleEnd entry) {
            Aisle aisle = aisles.get(trip.visits.get(visitIndex).aisle());
            double arrivedAt = events.now();
            aisleEntries++;
            aisle.enter(() -> {
                totalWait += events.now() - arrivedAt;
                pickInAisle(trip, visitIndex, entry, aisle);
            });
        }

        private void pickInAisle(Trip trip, int visitIndex, AisleEnd entry, Aisle aisle) {
            AisleVisit visit = trip.visits.get(visitIndex);
            boolean lastVisit = visitIndex == trip.visits.size() - 1;
            Location next = lastVisit ? Warehouse.DEPOT : trip.visits.get(visitIndex + 1).firstStop();
            AisleEnd exit = lastVisit ? AisleEnd.FRONT : warehouse.bestEndBetween(visit.lastStop(), next);

            double walked = warehouse.distanceToEnd(visit.firstStop(), entry)
                    + warehouse.distanceToEnd(visit.lastStop(), exit);
            for (int i = 1; i < visit.stops().size(); i++) {
                walked += warehouse.distance(visit.stops().get(i - 1), visit.stops().get(i));
            }
            int unitsToPick = visit.stops().stream().mapToInt(trip.units::get).sum();

            totalDistance += walked;
            double secondsInAisle = walked / config.walkingSpeedMetresPerSecond()
                    + unitsToPick * config.secondsPerUnit();
            events.scheduleIn(secondsInAisle, () -> {
                aisle.leave();
                double across = warehouse.distanceAcross(visit.lastStop(), next);
                walk(across, lastVisit
                        ? () -> finishOrder(trip.order)
                        : () -> requestAisle(trip, visitIndex + 1, exit));
            });
        }

        private void finishOrder(Order order) {
            ordersCompleted++;
            linesPicked += order.lines().size();
            startNextOrder();
        }

        private void walk(double metres, Runnable onArrival) {
            totalDistance += metres;
            events.scheduleIn(metres / config.walkingSpeedMetresPerSecond(), onArrival);
        }
    }

    private record Trip(Order order, Map<Location, Integer> units, List<AisleVisit> visits) {
    }
}
