package com.picksim.engine.simulation;

import java.util.Comparator;
import java.util.PriorityQueue;

/** Runs scheduled actions in time order and keeps the simulated clock. */
final class EventQueue {

    private record Event(double time, long sequence, Runnable action) {
    }

    // Events at the same moment run in the sequence they were scheduled, so runs are repeatable.
    private final PriorityQueue<Event> events = new PriorityQueue<>(
            Comparator.comparingDouble(Event::time).thenComparingLong(Event::sequence));
    private double now;
    private long nextSequence;

    double now() {
        return now;
    }

    void scheduleIn(double delaySeconds, Runnable action) {
        events.add(new Event(now + delaySeconds, nextSequence++, action));
    }

    void runUntilEmpty() {
        while (!events.isEmpty()) {
            Event event = events.remove();
            now = event.time();
            event.action().run();
        }
    }
}
