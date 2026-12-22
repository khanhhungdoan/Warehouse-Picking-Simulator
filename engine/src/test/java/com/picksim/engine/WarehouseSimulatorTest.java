package com.picksim.engine;

import com.picksim.engine.model.Order;
import com.picksim.engine.model.OrderLine;
import com.picksim.engine.model.Warehouse;
import com.picksim.engine.simulation.OrderGenerator;
import com.picksim.engine.simulation.SimulationConfig;
import com.picksim.engine.simulation.SimulationResult;
import com.picksim.engine.simulation.WarehouseSimulator;
import com.picksim.engine.strategy.PickingStrategy;
import com.picksim.engine.strategy.StrategyType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

class WarehouseSimulatorTest {

    private final Warehouse warehouse = new Warehouse(4, 10, 5, 1);
    private final PickingStrategy nearestFirst = StrategyType.NEAREST_FIRST.create();

    @Test
    void onePickerOneStopMatchesTheHandCalculation() {
        // 5 m across + 4 m in, 2 units x 3 s, then 9 m back
        SimulationResult result = simulator(1, 3).run(List.of(order("a", 1, 4, 2)), nearestFirst);

        assertThat(result.makespanSeconds()).isEqualTo(24);
        assertThat(result.totalDistanceMetres()).isEqualTo(18);
        assertThat(result.totalWaitSeconds()).isZero();
        assertThat(result.linesPerHour()).isEqualTo(150);
    }

    @Test
    void secondPickerWaitsUntilTheAisleIsFree() {
        // Each visit takes 4 m in + 3 s picking + 4 m out = 11 s, and both arrive after 5 s.
        List<Order> orders = List.of(order("a", 1, 4, 1), order("b", 1, 4, 1));

        SimulationResult result = simulator(2, 3).run(orders, nearestFirst);

        assertThat(result.totalWaitSeconds()).isEqualTo(11);
        assertThat(result.makespanSeconds()).isEqualTo(5 + 11 + 11 + 5);
    }

    @Test
    void aisleWithRoomForTwoLetsBothPickersInWithoutWaiting() {
        List<Order> orders = List.of(order("a", 1, 4, 1), order("b", 1, 4, 1));
        SimulationConfig roomForTwo = new SimulationConfig(2, 1, 3, 2);

        SimulationResult result = new WarehouseSimulator(warehouse, roomForTwo).run(orders, nearestFirst);

        assertThat(result.totalWaitSeconds()).isZero();
        assertThat(result.makespanSeconds()).isEqualTo(5 + 11 + 5);
    }

    @Test
    void thirdPickerWaitsWhenTheAisleHoldsTwo() {
        List<Order> orders = List.of(order("a", 1, 4, 1), order("b", 1, 4, 1), order("c", 1, 4, 1));
        SimulationConfig roomForTwo = new SimulationConfig(3, 1, 3, 2);

        SimulationResult result = new WarehouseSimulator(warehouse, roomForTwo).run(orders, nearestFirst);

        assertThat(result.totalWaitSeconds()).isEqualTo(11);
    }

    @Test
    void countsOneAisleEntryPerAisleVisit() {
        // Two stops in aisle 1 are one visit. Aisle 3 is a second visit.
        Order order = new Order("a", List.of(new OrderLine(warehouse.itemAt(1, 2), 1),
                new OrderLine(warehouse.itemAt(1, 6), 1), new OrderLine(warehouse.itemAt(3, 4), 1)));

        SimulationResult result = simulator(1, 3).run(List.of(order), nearestFirst);

        assertThat(result.aisleEntries()).isEqualTo(2);
        assertThat(result.aisleEntriesPerOrder()).isEqualTo(2);
    }

    @Test
    void unlimitedAislesMeanNobodyEverWaits() {
        List<Order> orders = new OrderGenerator(warehouse).generate(3, 60, 8);
        SimulationConfig unlimited = new SimulationConfig(6, 1, 3).withAisleCapacity(SimulationConfig.UNLIMITED);

        assertThat(new WarehouseSimulator(warehouse, unlimited).run(orders, nearestFirst).totalWaitSeconds()).isZero();
    }

    @Test
    void pickersInDifferentAislesDoNotWait() {
        List<Order> orders = List.of(order("a", 1, 4, 1), order("b", 2, 4, 1));

        SimulationResult result = simulator(2, 3).run(orders, nearestFirst);

        assertThat(result.totalWaitSeconds()).isZero();
        assertThat(result.makespanSeconds()).isEqualTo(10 + 11 + 10);
    }

    @ParameterizedTest
    @EnumSource(StrategyType.class)
    void walkedDistanceEqualsThePlannedRoutesEvenWithCongestion(StrategyType type) {
        List<Order> orders = new OrderGenerator(warehouse).generate(3, 60, 8);
        PickingStrategy strategy = type.create();
        double planned = orders.stream()
                .mapToDouble(order -> warehouse.tripDistance(
                        strategy.planRoute(warehouse, order.unitsByLocation().keySet())))
                .sum();

        SimulationResult result = simulator(6, 3).run(orders, strategy);

        assertThat(result.totalDistanceMetres()).isCloseTo(planned, within(1e-6));
        assertThat(result.totalWaitSeconds()).isPositive();
        assertThat(result.ordersCompleted()).isEqualTo(60);
        assertThat(result.linesPicked()).isEqualTo(480);
    }

    @ParameterizedTest
    @EnumSource(StrategyType.class)
    void sameSeedGivesTheSameResult(StrategyType type) {
        SimulationResult first = simulator(5, 3)
                .run(new OrderGenerator(warehouse).generate(42, 50, 6), type.create());
        SimulationResult second = simulator(5, 3)
                .run(new OrderGenerator(warehouse).generate(42, 50, 6), type.create());

        assertThat(second).isEqualTo(first);
    }

    @Test
    void differentSeedsGiveDifferentOrders() {
        OrderGenerator generator = new OrderGenerator(warehouse);
        assertThat(generator.generate(1, 10, 5)).isNotEqualTo(generator.generate(2, 10, 5));
    }

    @Test
    void rejectsStopsOutsideTheWarehouse() {
        Warehouse bigger = new Warehouse(20, 10, 5, 1);
        Order order = new Order("a", List.of(new OrderLine(bigger.itemAt(15, 1), 1)));

        assertThatThrownBy(() -> simulator(1, 3).run(List.of(order), nearestFirst))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private WarehouseSimulator simulator(int pickers, double secondsPerUnit) {
        return new WarehouseSimulator(warehouse, new SimulationConfig(pickers, 1, secondsPerUnit));
    }

    private Order order(String id, int aisle, int bay, int quantity) {
        return new Order(id, List.of(new OrderLine(warehouse.itemAt(aisle, bay), quantity)));
    }
}
