package com.picksim.engine;

import com.picksim.engine.model.Item;
import com.picksim.engine.model.Order;
import com.picksim.engine.model.OrderLine;
import com.picksim.engine.model.Warehouse;
import com.picksim.engine.simulation.OrderGenerator;
import com.picksim.engine.simulation.SimulationConfig;
import com.picksim.engine.simulation.WarehouseSimulator;
import com.picksim.engine.strategy.StrategyType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The engine checks its own input, so an impossible setting fails at once with a clear message
 * instead of producing nonsense (for example a walking speed of 0 would make every trip take forever).
 * These tests make sure the checks stay in place.
 */
class InputValidationTest {

    private final Warehouse warehouse = new Warehouse(2, 3, 5, 1);

    @Test
    void simulationConfigRejectsImpossibleSettings() {
        assertThatThrownBy(() -> new SimulationConfig(0, 1, 5))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("at least one picker");
        assertThatThrownBy(() -> new SimulationConfig(1, 0, 5))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("speed must be positive");
        assertThatThrownBy(() -> new SimulationConfig(1, 1, -1))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("pick time cannot be negative");
        assertThatThrownBy(() -> new SimulationConfig(1, 1, 5, 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("at least one picker");
    }

    @Test
    void simulationConfigRejectsNotANumber() {
        // NaN fails every comparison, so "speed <= 0" would let it through. The check is written as
        // "!(speed > 0)" on purpose, and this test keeps it that way.
        assertThatThrownBy(() -> new SimulationConfig(1, Double.NaN, 5))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new SimulationConfig(1, 1, Double.NaN))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void simulationConfigAcceptsTheEdgeValues() {
        SimulationConfig config = new SimulationConfig(1, 0.01, 0, SimulationConfig.UNLIMITED);

        assertThat(config.secondsPerUnit()).isZero();
        assertThat(config.aisleCapacity()).isEqualTo(SimulationConfig.UNLIMITED);
    }

    @Test
    void defaultConfigUsesTheAssumptionsStatedInTheReadme() {
        // The API builds every simulation with withPickers, and the README results assume these values.
        SimulationConfig config = SimulationConfig.withPickers(3);

        assertThat(config.pickers()).isEqualTo(3);
        assertThat(config.walkingSpeedMetresPerSecond()).isEqualTo(1.0);
        assertThat(config.secondsPerUnit()).isEqualTo(5.0);
        assertThat(config.aisleCapacity()).isEqualTo(1);
    }

    @Test
    void simulatorNeedsAtLeastOneOrder() {
        WarehouseSimulator simulator = new WarehouseSimulator(warehouse, SimulationConfig.withPickers(1));

        assertThatThrownBy(() -> simulator.run(List.of(), StrategyType.NEAREST_FIRST.create()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("at least one order");
    }

    @Test
    void orderGeneratorRejectsSizesOutOfRange() {
        OrderGenerator generator = new OrderGenerator(warehouse);
        int shelves = warehouse.aisles() * warehouse.baysPerAisle();

        assertThatThrownBy(() -> generator.generate(1, 0, 1)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> generator.generate(1, 1, 0)).isInstanceOf(IllegalArgumentException.class);
        // Each line in an order is a different shelf, so an order cannot have more lines than there are shelves.
        assertThatThrownBy(() -> generator.generate(1, 1, shelves + 1))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("out of range");
    }

    @Test
    void orderGeneratorAcceptsAnOrderThatUsesEveryShelf() {
        int shelves = warehouse.aisles() * warehouse.baysPerAisle();

        List<Order> orders = new OrderGenerator(warehouse).generate(1, 1, shelves);

        assertThat(orders.getFirst().lines()).hasSize(shelves);
    }

    @Test
    void orderNeedsALineAndEachLineNeedsAtLeastOneUnit() {
        Item item = warehouse.itemAt(1, 1);

        assertThatThrownBy(() -> new Order("empty", List.of()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("at least one line");
        assertThatThrownBy(() -> new OrderLine(item, 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("at least 1");
        assertThatThrownBy(() -> new OrderLine(null, 1)).isInstanceOf(NullPointerException.class);
    }
}
