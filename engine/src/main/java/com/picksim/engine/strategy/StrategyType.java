package com.picksim.engine.strategy;

import java.util.function.Supplier;

/** The strategies a caller can choose by name. Adding a strategy means adding one line here. */
public enum StrategyType {
    NEAREST_FIRST(NearestFirstStrategy::new),
    S_SHAPE(SShapeStrategy::new),
    TWO_OPT(() -> new TwoOptStrategy(new NearestFirstStrategy())),
    MIDPOINT(MidpointStrategy::new),
    S_SHAPE_TWO_OPT(() -> new TwoOptStrategy(new SShapeStrategy()));

    private final Supplier<PickingStrategy> factory;

    StrategyType(Supplier<PickingStrategy> factory) {
        this.factory = factory;
    }

    public PickingStrategy create() {
        return factory.get();
    }
}
