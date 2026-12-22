package com.picksim.engine.model;

import java.util.Objects;

public record Item(String sku, Location location) {
    public Item {
        Objects.requireNonNull(sku, "sku");
        Objects.requireNonNull(location, "location");
    }
}
