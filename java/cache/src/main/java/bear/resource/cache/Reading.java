package bear.resource.cache;

import java.util.HashMap;
import java.util.HashSet;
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
    private final Set<String> made = new HashSet<>();
    private final Set<String> needed = new HashSet<>();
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

    synchronized void dependOn(String tag, String version) {
        // The first version stays: when a tag was purged between two reads, the state is out of date
        versions.putIfAbsent(tag, version);
    }

    /** The tag had no version before. When nothing is kept with it, it is to go again: anybody may ask for what is not there. */
    synchronized void hasMade(String tag) {
        made.add(tag);
    }

    /** It has read a state that is kept. */
    synchronized void include(Entry kept) {
        kept.versions().forEach(this::dependOn);
        needed.addAll(kept.versions().keySet());
        complete &= kept.complete();
    }

    /** It has read a state that is not kept: this one may be, with the versions that were made for that. */
    void include(Reading other) {
        var its = other.versions();
        var itsMade = other.unneeded();
        var itsNeeded = other.needed();
        var itsComplete = other.isComplete();
        synchronized (this) {
            its.forEach(this::dependOn);
            made.addAll(itsMade);
            needed.addAll(itsNeeded);
            complete &= itsComplete;
        }
    }

    /** The versions made while this was read that no kept state has. */
    synchronized Set<String> unneeded() {
        var unneeded = new HashSet<>(made);
        unneeded.removeAll(needed);

        return unneeded;
    }

    private synchronized Set<String> needed() {
        return Set.copyOf(needed);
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
