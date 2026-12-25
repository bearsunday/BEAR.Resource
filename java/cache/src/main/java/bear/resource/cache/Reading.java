package bear.resource.cache;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Executor;
import org.jspecify.annotations.Nullable;

/**
 * A state that is being read, and what it has been found to depend on.
 *
 * <p>It is of the thread that reads the state, and of each thread that reads a part for it, which may be at the same time.
 */
final class Reading {
    private static final ThreadLocal<@Nullable Reading> CURRENT = new ThreadLocal<>();

    private final Map<String, String> versions = new HashMap<>();
    private final Set<String> declared;
    private boolean shareable = true;
    private boolean complete = true;
    private @Nullable String unpurged;

    /** @param declared the resources its {@link DependsOnResource} name */
    Reading(Set<String> declared) {
        this.declared = declared;
    }

    /** What the thread is reading, or null when no state that is kept. */
    static @Nullable Reading current() {
        return CURRENT.get();
    }

    static void setCurrent(@Nullable Reading reading) {
        if (reading == null) {
            CURRENT.remove();
        } else {
            CURRENT.set(reading);
        }
    }

    /** An executor whose tasks read for the state that is being read where they are handed over. */
    static Executor carriedBy(Executor executor) {
        return task -> {
            var reading = current();
            executor.execute(reading == null ? task : () -> {
                var other = current();
                setCurrent(reading);
                try {
                    task.run();
                } finally {
                    setCurrent(other);
                }
            });
        };
    }

    synchronized void dependOn(Map<String, String> others) {
        // The first version stays: when a tag was purged between two reads, the state is out of date
        others.forEach(versions::putIfAbsent);
    }

    /** It has read a state that depends on these. */
    synchronized void include(Map<String, String> others, boolean complete) {
        dependOn(others);
        this.complete &= complete;
    }

    synchronized void cannotShare() {
        shareable = false;
        complete = false;
    }

    /** It has read a resource that is not kept and not declared, so nobody would tell that it is out of date. */
    synchronized void hasReadUnpurged(String base) {
        unpurged = unpurged == null ? base : unpurged;
        cannotShare();
    }

    synchronized @Nullable String unpurged() {
        return unpurged;
    }

    boolean declares(String base) {
        return declared.contains(base);
    }

    synchronized void isIncomplete() {
        complete = false;
    }

    synchronized boolean isShareable() {
        return shareable;
    }

    synchronized boolean isComplete() {
        return complete;
    }

    synchronized Map<String, String> versions() {
        return Map.copyOf(versions);
    }
}
