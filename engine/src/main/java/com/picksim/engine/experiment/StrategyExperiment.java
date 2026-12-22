package com.picksim.engine.experiment;

import com.picksim.engine.model.Order;
import com.picksim.engine.model.Warehouse;
import com.picksim.engine.simulation.OrderGenerator;
import com.picksim.engine.simulation.SimulationConfig;
import com.picksim.engine.simulation.SimulationResult;
import com.picksim.engine.simulation.WarehouseSimulator;
import com.picksim.engine.strategy.StrategyType;

import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Compares every strategy with nearest-first and prints a Markdown table.
 * All strategies get exactly the same order sets, so differences come from the strategy, not from luck.
 */
public final class StrategyExperiment {

    private static final int ORDER_SETS = 200;
    private static final int ORDERS_PER_SET = 100;
    private static final int BAYS_PER_AISLE = 30;
    private static final int MAIN_AISLES = 10;

    private StrategyExperiment() {
    }

    public static void main(String[] args) {
        System.out.printf(Locale.ROOT, "%d order sets, %d orders each, %d bays per aisle%n%n",
                ORDER_SETS, ORDERS_PER_SET, BAYS_PER_AISLE);
        System.out.println("| Aisles | Lines per order | Pickers | Strategy | Lines/hour | Throughput vs nearest-first (95% CI) "
                + "| Distance vs nearest-first | Time spent waiting |");
        System.out.println("|---|---|---|---|---|---|---|---|");
        for (int linesPerOrder : new int[] {5, 15, 30}) {
            for (int pickers : new int[] {1, 5, 10}) {
                runScenario(MAIN_AISLES, linesPerOrder, pickers);
            }
        }
        // Does the result for large orders and many pickers also hold in smaller and larger buildings?
        for (int aisles : new int[] {5, 20}) {
            runScenario(aisles, 30, 10);
        }
    }

    private static void runScenario(int aisles, int linesPerOrder, int pickers) {
        Warehouse warehouse = new Warehouse(aisles, BAYS_PER_AISLE, 5.0, 1.0);
        WarehouseSimulator simulator = new WarehouseSimulator(warehouse, SimulationConfig.withPickers(pickers));
        OrderGenerator generator = new OrderGenerator(warehouse);
        Map<StrategyType, SimulationResult[]> results = new EnumMap<>(StrategyType.class);
        for (StrategyType type : StrategyType.values()) {
            results.put(type, new SimulationResult[ORDER_SETS]);
        }
        for (int seed = 0; seed < ORDER_SETS; seed++) {
            List<Order> orders = generator.generate(seed, ORDERS_PER_SET, linesPerOrder);
            for (StrategyType type : StrategyType.values()) {
                results.get(type)[seed] = simulator.run(orders, type.create());
            }
        }
        for (StrategyType type : StrategyType.values()) {
            printRow(aisles, linesPerOrder, pickers, type,
                    results.get(type), results.get(StrategyType.NEAREST_FIRST));
        }
    }

    private static void printRow(int aisles, int linesPerOrder, int pickers, StrategyType type,
                                 SimulationResult[] results, SimulationResult[] baseline) {
        Statistics throughput = new Statistics();
        Statistics throughputChange = new Statistics();
        Statistics distanceChange = new Statistics();
        Statistics waitShare = new Statistics();
        for (int i = 0; i < results.length; i++) {
            SimulationResult result = results[i];
            throughput.add(result.linesPerHour());
            throughputChange.add(percentChange(baseline[i].linesPerHour(), result.linesPerHour()));
            distanceChange.add(percentChange(baseline[i].totalDistanceMetres(), result.totalDistanceMetres()));
            waitShare.add(100 * result.totalWaitSeconds() / (result.makespanSeconds() * pickers));
        }
        String change = type == StrategyType.NEAREST_FIRST ? "baseline" : String.format(Locale.ROOT,
                "%+.1f%% (%+.1f to %+.1f)", throughputChange.mean(),
                throughputChange.mean() - throughputChange.marginOfError95(),
                throughputChange.mean() + throughputChange.marginOfError95());
        System.out.printf(Locale.ROOT, "| %d | %d | %d | %s | %.0f | %s | %+.1f%% | %.0f%% |%n",
                aisles, linesPerOrder, pickers, type, throughput.mean(), change, distanceChange.mean(), waitShare.mean());
    }

    private static double percentChange(double from, double to) {
        return (to - from) / from * 100;
    }
}
