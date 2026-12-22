package com.picksim.engine.simulation;

import java.util.ArrayDeque;
import java.util.Queue;

/** An aisle that fits one picker at a time. Others wait outside, first come, first served. */
final class Aisle {

    private final Queue<Runnable> waiting = new ArrayDeque<>();
    private boolean occupied;

    /** Runs {@code onEntered} now if the aisle is free, otherwise when it is this picker's turn. */
    void enter(Runnable onEntered) {
        if (occupied) {
            waiting.add(onEntered);
        } else {
            occupied = true;
            onEntered.run();
        }
    }

    void leave() {
        Runnable next = waiting.poll();
        if (next == null) {
            occupied = false;
        } else {
            next.run();
        }
    }
}
