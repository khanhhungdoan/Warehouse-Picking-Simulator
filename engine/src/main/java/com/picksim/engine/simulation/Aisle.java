package com.picksim.engine.simulation;

import java.util.ArrayDeque;
import java.util.Queue;

/**
 * An aisle that fits a limited number of pickers at a time. Others wait outside, first come, first served.
 * It does not matter which end a picker enters from: the model has no direction of travel.
 */
final class Aisle {

    private final Queue<Runnable> waiting = new ArrayDeque<>();
    private final int capacity;
    private int occupants;

    Aisle(int capacity) {
        this.capacity = capacity;
    }

    /** Runs {@code onEntered} now if there is room, otherwise when it is this picker's turn. */
    void enter(Runnable onEntered) {
        if (occupants < capacity) {
            occupants++;
            onEntered.run();
        } else {
            waiting.add(onEntered);
        }
    }

    /** The place of the picker who leaves goes straight to the next one in the queue, if any. */
    void leave() {
        Runnable next = waiting.poll();
        if (next == null) {
            occupants--;
        } else {
            next.run();
        }
    }
}
