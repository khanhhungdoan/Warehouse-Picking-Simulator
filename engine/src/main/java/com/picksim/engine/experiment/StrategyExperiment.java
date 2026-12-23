package com.picksim.engine.experiment;

import com.picksim.engine.model.Location;
import com.picksim.engine.model.Order;
import com.picksim.engine.model.Warehouse;
import com.picksim.engine.simulation.OrderGenerator;
import com.picksim.engine.simulation.SimulationConfig;
import com.picksim.engine.simulation.SimulationResult;
import com.picksim.engine.simulation.WarehouseSimulator;
import com.picksim.engine.strategy.PickingStrategy;
import com.picksim.engine.strategy.StrategyType;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Compares the strategies with nearest-first and prints Markdown tables.
 * All strategies get exactly the same order sets, so differences come from the strategy, not from luck.
 */
public final class StrategyExperiment {

    private static final int ORDER_SETS = 200;
    private static final int ORDERS_PER_SET = 100;
    private static final int BAYS_PER_AISLE = 30;
    private static final String BASELINE = StrategyType.NEAREST_FIRST.name();

    private StrategyExperiment() {
    }

    public static void main(String[] args) {
        System.out.printf(Locale.ROOT, "%d order sets, %d orders each, %d bays per aisle. Changes are the mean of the"
                + " per-order-set changes, with a 95%% confidence interval.%n", ORDER_SETS, ORDERS_PER_SET, BAYS_PER_AISLE);

        section("Main results: 10 aisles, one picker per aisle");
        for (int linesPerOrder : new int[] {5, 15, 30}) {
            for (int pickers : new int[] {1, 2, 5, 10}) {
                run(10, linesPerOrder, pickers, 1, allStrategies());
            }
        }

        section("Other building sizes: 30 lines per order, 10 pickers");
        for (int aisles : new int[] {5, 20}) {
            run(aisles, 30, 10, 1, allStrategies());
        }

        section("Aisle capacity: 10 aisles, 30 lines per order, 10 pickers");
        run(10, 30, 10, 2, allStrategies());
        run(10, 30, 10, SimulationConfig.UNLIMITED, allStrategies());

        // In 5 aisles, 10 pickers is more than the aisles can hold. Does the gain survive saturation?
        section("Saturation: 5 aisles, 30 lines per order");
        for (int pickers : new int[] {3, 5, 10}) {
            run(5, 30, pickers, 1, allStrategies());
        }
        run(5, 30, 10, 2, allStrategies());

        // Is the S-shape gain from entering each aisle once, or from the serpentine itself?
        section("Control: one visit per aisle without the serpentine");
        Map<String, Supplier<PickingStrategy>> control = new LinkedHashMap<>();
        control.put(BASELINE, StrategyType.NEAREST_FIRST::create);
        control.put(StrategyType.S_SHAPE.name(), StrategyType.S_SHAPE::create);
        control.put("EACH_AISLE_FRONT_TO_BACK", StrategyExperiment::eachAisleFrontToBack);
        run(10, 30, 10, 1, control);
    }

    /** Visits each aisle once, like S-shape, but always walks it from the front to the back. */
    private static PickingStrategy eachAisleFrontToBack() {
        return (warehouse, stops) -> new ArrayList<>(stops.stream()
                .sorted(Comparator.comparingInt(Location::aisle).thenComparingInt(Location::bay))
                .toList());
    }

    private static Map<String, Supplier<PickingStrategy>> allStrategies() {
        Map<String, Supplier<PickingStrategy>> strategies = new LinkedHashMap<>();
        for (StrategyType type : StrategyType.values()) {
            strategies.put(type.name(), type::create);
        }
        return strategies;
    }

    private static void section(String title) {
        System.out.printf("%n### %s%n%n", title);
        System.out.println("| Aisles | Lines per order | Pickers | Aisle capacity | Strategy | Lines/hour "
                + "| Throughput vs nearest-first (95% CI) | Distance vs nearest-first | Aisle entries per order "
                + "| Time spent waiting |");
        System.out.println("|---|---|---|---|---|---|---|---|---|---|");
    }

    /** The first strategy in the map is the baseline. */
    private static void run(int aisles, int linesPerOrder, int pickers, int aisleCapacity,
                            Map<String, Supplier<PickingStrategy>> strategies) {
        Warehouse warehouse = new Warehouse(aisles, BAYS_PER_AISLE, 5.0, 1.0);
        SimulationConfig config = SimulationConfig.withPickers(pickers).withAisleCapacity(aisleCapacity);
        WarehouseSimulator simulator = new WarehouseSimulator(warehouse, config);
        OrderGenerator generator = new OrderGenerator(warehouse);

        Map<String, SimulationResult[]> results = new LinkedHashMap<>();
        strategies.keySet().forEach(name -> results.put(name, new SimulationResult[ORDER_SETS]));
        for (int seed = 0; seed < ORDER_SETS; seed++) {
            List<Order> orders = generator.generate(seed, ORDERS_PER_SET, linesPerOrder);
            for (Map.Entry<String, Supplier<PickingStrategy>> strategy : strategies.entrySet()) {
                results.get(strategy.getKey())[seed] = simulator.run(orders, strategy.getValue().get());
            }
        }

        SimulationResult[] baseline = results.values().iterator().next();
        String capacity = aisleCapacity == SimulationConfig.UNLIMITED ? "unlimited" : String.valueOf(aisleCapacity);
        for (Map.Entry<String, SimulationResult[]> entry : results.entrySet()) {
            String prefix = String.format(Locale.ROOT, "| %d | %d | %d | %s | %s |",
                    aisles, linesPerOrder, pickers, capacity, entry.getKey());
            printRow(prefix, entry.getValue(), baseline, entry.getValue() == baseline, pickers);
        }
    }

    private static void printRow(String prefix, SimulationResult[] results, SimulationResult[] baseline,
                                 boolean isBaseline, int pickers) {
        Statistics throughput = new Statistics();
        Statistics throughputChange = new Statistics();
        Statistics distanceChange = new Statistics();
        Statistics entries = new Statistics();
        Statistics waitShare = new Statistics();
        for (int i = 0; i < results.length; i++) {
            SimulationResult result = results[i];
            throughput.add(result.linesPerHour());
            throughputChange.add(percentChange(baseline[i].linesPerHour(), result.linesPerHour()));
            distanceChange.add(percentChange(baseline[i].totalDistanceMetres(), result.totalDistanceMetres()));
            entries.add(result.aisleEntriesPerOrder());
            waitShare.add(100 * result.totalWaitSeconds() / (result.makespanSeconds() * pickers));
        }
        String change = isBaseline ? "baseline" : String.format(Locale.ROOT,
                "%+.1f%% (%+.1f to %+.1f)", throughputChange.mean(),
                throughputChange.mean() - throughputChange.marginOfError95(),
                throughputChange.mean() + throughputChange.marginOfError95());
        System.out.printf(Locale.ROOT, "%s %.0f | %s | %+.1f%% | %.2f | %.0f%% |%n",
                prefix, throughput.mean(), change, distanceChange.mean(), entries.mean(), waitShare.mean());
    }

    private static double percentChange(double from, double to) {
        return (to - from) / from * 100;
    }
}
