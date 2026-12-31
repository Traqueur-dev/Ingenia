package fr.traqueur.ingenia.internal.machine;

import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;

/** Only visits the machines that have something to do. */
public final class Scheduler {

    public static final long NEVER = Long.MAX_VALUE;

    private record Visit(long at, PlacedMachine machine) {}

    private final Map<PlacedMachine, Long> due = new HashMap<>();
    private final PriorityQueue<Visit> visits = new PriorityQueue<>(Comparator.comparingLong(Visit::at));
    private final Set<PlacedMachine> visited = new LinkedHashSet<>();
    private final Consumer<PlacedMachine> save;
    private final Logger logger;
    private long now;

    public Scheduler(Consumer<PlacedMachine> save, Logger logger) {
        this.save = save;
        this.logger = logger;
    }

    /** An item has moved. Possible at any time, even during a visit. */
    public void wake(PlacedMachine machine) {
        plan(machine, now + 1);
    }

    /** It is broken, or its chunk unloads. Nothing wakes it or saves it any more. */
    public void remove(PlacedMachine machine) {
        machine.markRemoved();
        due.remove(machine);
        visited.remove(machine);
    }

    public void tick() {
        now++;
        while (!visits.isEmpty() && visits.peek().at() <= now) {
            Visit visit = visits.poll();
            if (due.remove(visit.machine(), visit.at())) {   // otherwise, the visit was replaced
                visit(visit.machine());
            }
        }
        // At most one write per machine and per tick
        List<PlacedMachine> toSave = List.copyOf(visited);
        visited.clear();
        toSave.forEach(machine -> attempt(machine, () -> save.accept(machine)));
    }

    private void visit(PlacedMachine machine) {
        visited.add(machine);
        attempt(machine, () -> {
            long next = machine.run(now);
            if (next != NEVER) {
                plan(machine, next);
            }
            machine.notifyCompleted();   // last: the host can break the machine
        });
    }

    /** A failing machine keeps its content, and only stops itself. */
    private void attempt(PlacedMachine machine, Runnable action) {
        try {
            action.run();
        } catch (RuntimeException | LinkageError e) {
            due.remove(machine);
            if (machine.fail()) {   // one trace per failure
                logger.log(Level.SEVERE, "Machine stopped at " + machine.location(), e);
            }
        }
    }

    /** The nearest visit wins: a wake is never lost. */
    private void plan(PlacedMachine machine, long at) {
        long next = Math.max(at, now + 1);   // never twice in the same tick
        if (machine.isRemoved()) {
            return;
        }
        Long planned = due.get(machine);
        if (planned != null && planned <= next) {
            return;
        }
        due.put(machine, next);
        visits.add(new Visit(next, machine));
        if (visits.size() > 64 + 2 * due.size()) {   // the replaced visits pile up
            visits.clear();
            due.forEach((waiting, tick) -> visits.add(new Visit(tick, waiting)));
        }
    }

    public long now() {
        return now;
    }

    /** The visits in memory, replaced ones included. */
    public int size() {
        return visits.size();
    }
}
