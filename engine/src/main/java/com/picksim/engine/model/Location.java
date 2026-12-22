package com.picksim.engine.model;

/** A shelf position. Aisles count from 0; bays count from 1, because bay 0 is the front cross-aisle. */
public record Location(int aisle, int bay) {
}
