package com.picksim.engine;

import com.picksim.engine.model.Item;
import com.picksim.engine.model.Order;
import com.picksim.engine.model.OrderLine;
import com.picksim.engine.model.Warehouse;
import com.picksim.engine.simulation.OrderGenerator;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Every experiment result depends on the orders this generator makes, so these tests pin down
 * what it promises: correct order sizes, valid shelves and quantities, the same orders for the
 * same seed, and uneven demand where 20% of the items get about 80% of the picks.
 */
class OrderGeneratorTest {

    // The building the README experiment uses: 10 aisles of 30 bays.
    private final Warehouse warehouse = new Warehouse(10, 30, 5, 1);
    private final OrderGenerator generator = new OrderGenerator(warehouse);

    @Test
    void ordersHaveTheRequestedSizeAndValidLines() {
        List<Order> orders = generator.generate(5, 200, 15);

        assertThat(orders).hasSize(200);
        assertThat(orders.get(0).id()).isEqualTo("order-1");
        assertThat(orders.get(199).id()).isEqualTo("order-200");
        for (Order order : orders) {
            assertThat(order.lines()).hasSize(15);
            // The same item never appears twice in one order; the quantity says how many to pick.
            assertThat(order.lines().stream().map(OrderLine::item).distinct()).hasSize(15);
            for (OrderLine line : order.lines()) {
                assertThat(warehouse.contains(line.item().location())).isTrue();
                assertThat(line.quantity()).isBetween(1, 3);
            }
        }
    }

    @Test
    void sameSeedGivesExactlyTheSameOrders() {
        assertThat(generator.generate(42, 50, 10)).isEqualTo(generator.generate(42, 50, 10));
    }

    @Test
    void anOrderCanUseEveryShelfInTheWarehouse() {
        // linesPerOrder may equal the number of shelves; the order then contains every item once.
        Warehouse small = new Warehouse(2, 3, 5, 1);
        Order order = new OrderGenerator(small).generate(1, 1, 6).get(0);

        assertThat(order.lines().stream().map(line -> line.item().location()).distinct()).hasSize(6);
    }

    @Test
    void twentyPercentOfItemsGetAboutEightyPercentOfPicks() {
        Map<Item, Integer> picksPerItem = new HashMap<>();
        int totalPicks = 0;
        for (Order order : generator.generate(1, 2000, 15)) {
            for (OrderLine line : order.lines()) {
                picksPerItem.merge(line.item(), 1, Integer::sum);
                totalPicks++;
            }
        }

        List<Integer> counts = new ArrayList<>(picksPerItem.values());
        counts.sort(Comparator.reverseOrder());
        int popularItems = warehouse.aisles() * warehouse.baysPerAisle() / 5; // 20% of 300 shelves
        int popularPicks = counts.stream().limit(popularItems).collect(Collectors.summingInt(Integer::intValue));
        double popularShare = (double) popularPicks / totalPicks;

        // Measured 0.81 to 0.84 for the order sizes the experiment uses (5, 15 and 30 lines).
        // Very large orders get less skew (about 0.75 at 60 lines), because an order cannot hold
        // the same popular item twice. The range survives a different seed but fails if the skew
        // is lost: equal demand for every item would give about 0.2.
        assertThat(popularShare).isBetween(0.75, 0.9);
    }
}
