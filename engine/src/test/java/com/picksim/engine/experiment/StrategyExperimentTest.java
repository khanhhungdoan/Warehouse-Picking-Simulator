package com.picksim.engine.experiment;

import com.picksim.engine.experiment.StrategyExperiment.Row;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.OutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The experiment makes the tables in the README. These tests use 20 order sets instead of 200,
 * so they run in about a second, and check that the main claims still come out of the program.
 */
class StrategyExperimentTest {

    private final StrategyExperiment experiment =
            new StrategyExperiment(20, 100, new PrintStream(OutputStream.nullOutputStream()));

    @Test
    void baselineIsComparedWithItself() {
        Row baseline = rowFor(experiment.scenario(10, 30, 10, 1, StrategyExperiment.allStrategies()), "NEAREST_FIRST");

        assertThat(baseline.baseline()).isTrue();
        assertThat(baseline.throughputChange()).isZero();
        assertThat(baseline.distanceChange()).isZero();
    }

    @Test
    void sShapeWinsClearlyInTheBusyCase() {
        Row sShape = rowFor(experiment.scenario(10, 30, 10, 1, StrategyExperiment.allStrategies()), "S_SHAPE");

        // The README says +14.3% with 200 order sets. With 20 the interval is wider, but it must stay clearly positive.
        assertThat(sShape.throughputChange() - sShape.throughputMargin()).isGreaterThan(10);
        assertThat(sShape.aisleEntriesPerOrder()).isLessThan(10);
    }

    @Test
    void gainShrinksWhenTwoPickersFitInAnAisle() {
        Row sShape = rowFor(experiment.scenario(10, 30, 10, 2, StrategyExperiment.allStrategies()), "S_SHAPE");

        assertThat(sShape.throughputChange()).isBetween(0.0, 5.0);
    }

    @Test
    void sameSettingsPrintTheSameTablesWithOneRowPerStrategy() {
        String first = printAll(3, 20);
        String second = printAll(3, 20);

        assertThat(second).isEqualTo(first);
        // 20 scenarios with all 5 strategies, plus the control table with 3 rows.
        long dataRows = first.lines().filter(line -> line.matches("\\| \\d.*")).count();
        assertThat(dataRows).isEqualTo(20 * 5 + 3);
    }

    @Test
    void needsAtLeastTwoOrderSetsForAConfidenceInterval() {
        assertThatThrownBy(() -> new StrategyExperiment(1, 100, System.out))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private static String printAll(int orderSets, int ordersPerSet) {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        new StrategyExperiment(orderSets, ordersPerSet, new PrintStream(bytes, true, StandardCharsets.UTF_8)).runAll();
        return bytes.toString(StandardCharsets.UTF_8);
    }

    private static Row rowFor(List<Row> rows, String strategy) {
        return rows.stream().filter(row -> row.strategy().equals(strategy)).findFirst().orElseThrow();
    }
}
