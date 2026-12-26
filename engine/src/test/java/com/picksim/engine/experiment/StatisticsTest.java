package com.picksim.engine.experiment;

import org.junit.jupiter.api.Test;

import java.util.NoSuchElementException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

/**
 * Statistics turns the 200 per-set changes into the "+14.3% (+13.8 to +14.7)" numbers in the README,
 * so the expected values here are worked out by hand.
 */
class StatisticsTest {

    private static Statistics of(double... values) {
        Statistics statistics = new Statistics();
        for (double value : values) {
            statistics.add(value);
        }
        return statistics;
    }

    @Test
    void meanIsTheAverage() {
        assertThat(of(2, 4, 4, 4, 5, 5, 7, 9).mean()).isEqualTo(5.0);
    }

    @Test
    void marginOfErrorMatchesAHandCalculation() {
        // Mean 0. Sample standard deviation: sqrt((1 + 1) / (2 - 1)) = sqrt(2).
        // Standard error: sqrt(2) / sqrt(2) = 1, so the margin is 1.96 * 1.
        assertThat(of(-1, 1).marginOfError95()).isCloseTo(1.96, within(1e-12));
    }

    @Test
    void marginOfErrorUsesTheSampleStandardDeviation() {
        // Squared differences from the mean 5 add up to 32. Dividing by n - 1 = 7 (not by n = 8)
        // gives the sample variance 32 / 7, so the margin is 1.96 * sqrt(32 / 7) / sqrt(8) = 1.4816.
        assertThat(of(2, 4, 4, 4, 5, 5, 7, 9).marginOfError95()).isCloseTo(1.4816, within(1e-4));
    }

    @Test
    void identicalValuesHaveNoUncertainty() {
        assertThat(of(3, 3, 3, 3).marginOfError95()).isZero();
    }

    @Test
    void moreSamplesWithTheSameSpreadGiveANarrowerInterval() {
        Statistics few = of(-1, 1);
        Statistics many = of(-1, 1, -1, 1, -1, 1, -1, 1);

        assertThat(many.mean()).isEqualTo(few.mean());
        assertThat(many.marginOfError95()).isLessThan(few.marginOfError95());
    }

    @Test
    void marginOfErrorOfOneValueFailsInsteadOfReturningNaN() {
        assertThatThrownBy(() -> of(5).marginOfError95())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("at least 2 values");
    }

    @Test
    void meanOfNoValuesFailsInsteadOfReturningZero() {
        assertThatThrownBy(() -> new Statistics().mean()).isInstanceOf(NoSuchElementException.class);
    }
}
