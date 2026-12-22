package com.picksim.engine.model;

import java.util.Objects;

public record OrderLine(Item item, int quantity) {
    public OrderLine {
        Objects.requireNonNull(item, "item");
        if (quantity < 1) {
            throw new IllegalArgumentException("quantity must be at least 1");
        }
    }
}
