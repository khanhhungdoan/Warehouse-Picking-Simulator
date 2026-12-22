package com.picksim.engine.simulation;

import com.picksim.engine.model.Item;
import com.picksim.engine.model.Order;
import com.picksim.engine.model.OrderLine;
import com.picksim.engine.model.Warehouse;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * Creates random orders. The same warehouse, seed and sizes always give the same orders.
 *
 * <p>Demand is uneven, as in many real warehouses: a random 20% of the items get about 80% of the picks.
 */
public final class OrderGenerator {

    private static final double POPULAR_SHARE_OF_ITEMS = 0.2;
    private static final double POPULAR_SHARE_OF_PICKS = 0.8;
    private static final int MAX_QUANTITY = 3;

    private final Warehouse warehouse;

    public OrderGenerator(Warehouse warehouse) {
        this.warehouse = warehouse;
    }

    public List<Order> generate(long seed, int orderCount, int linesPerOrder) {
        List<Item> items = allItems();
        if (orderCount < 1 || linesPerOrder < 1 || linesPerOrder > items.size()) {
            throw new IllegalArgumentException("order count or lines per order is out of range");
        }
        Random random = new Random(seed);
        Collections.shuffle(items, random);
        int popularCount = Math.max(1, (int) (items.size() * POPULAR_SHARE_OF_ITEMS));

        List<Order> orders = new ArrayList<>(orderCount);
        for (int i = 1; i <= orderCount; i++) {
            Set<Item> chosen = new LinkedHashSet<>();
            while (chosen.size() < linesPerOrder) {
                boolean popular = random.nextDouble() < POPULAR_SHARE_OF_PICKS;
                chosen.add(items.get(random.nextInt(popular ? popularCount : items.size())));
            }
            List<OrderLine> lines = new ArrayList<>(linesPerOrder);
            for (Item item : chosen) {
                lines.add(new OrderLine(item, 1 + random.nextInt(MAX_QUANTITY)));
            }
            orders.add(new Order("order-" + i, lines));
        }
        return orders;
    }

    private List<Item> allItems() {
        List<Item> items = new ArrayList<>();
        for (int aisle = 0; aisle < warehouse.aisles(); aisle++) {
            for (int bay = 1; bay <= warehouse.baysPerAisle(); bay++) {
                items.add(warehouse.itemAt(aisle, bay));
            }
        }
        return items;
    }
}
