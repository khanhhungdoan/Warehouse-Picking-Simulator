package com.picksim.engine.strategy;

import com.picksim.engine.model.Location;
import com.picksim.engine.model.Warehouse;

import java.util.Collection;
import java.util.List;

/** Decides in which sequence one picker visits the stops of one order. */
@FunctionalInterface
public interface PickingStrategy {

    /**
     * @param stops distinct locations to visit; may be empty
     * @return a new list with exactly the same locations, in visiting sequence (empty for no stops)
     */
    List<Location> planRoute(Warehouse warehouse, Collection<Location> stops);
}
