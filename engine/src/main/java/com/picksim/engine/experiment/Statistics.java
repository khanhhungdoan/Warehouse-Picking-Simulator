package com.picksim.engine.experiment;

import java.util.ArrayList;
import java.util.List;

/** Mean and 95% confidence interval of a sample. */
final class Statistics {

    private final List<Double> values = new ArrayList<>();

    void add(double value) {
        values.add(value);
    }

    double mean() {
        return values.stream().mapToDouble(Double::doubleValue).average().orElseThrow();
    }

    /** Uses the normal approximation (1.96 standard errors), which is fine for the 200 samples used here. */
    double marginOfError95() {
        // The spread needs at least two values. With one, the formula below would divide 0 by 0 and return NaN.
        if (values.size() < 2) {
            throw new IllegalStateException("a margin of error needs at least 2 values, got " + values.size());
        }
        double mean = mean();
        double squaredDifferences = values.stream().mapToDouble(value -> Math.pow(value - mean, 2)).sum();
        double standardDeviation = Math.sqrt(squaredDifferences / (values.size() - 1));
        return 1.96 * standardDeviation / Math.sqrt(values.size());
    }
}
