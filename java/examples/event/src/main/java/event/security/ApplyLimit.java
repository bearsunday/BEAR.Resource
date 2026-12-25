package event.security;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/** Ten applications an hour from one address. It counts in memory, so each process counts for itself. */
@Component
public class ApplyLimit {
    private static final int LIMIT = 10;
    private static final Duration INTERVAL = Duration.ofHours(1);
    private final Map<String, Deque<Instant>> tries = new HashMap<>();
    private final Clock clock;

    ApplyLimit(Clock clock) {
        this.clock = clock;
    }

    /** Counts one more, unless there are already too many. */
    public synchronized boolean allows() {
        var now = clock.instant();
        var oldest = now.minus(INTERVAL);
        tries.values().removeIf(times -> {
            times.removeIf(time -> !time.isAfter(oldest));

            return times.isEmpty();
        });
        var times = tries.computeIfAbsent(address(), address -> new ArrayDeque<>());
        if (times.size() >= LIMIT) {
            return false;
        }

        times.add(now);

        return true;
    }

    /** Starts counting again, as for the next test. */
    public synchronized void reset() {
        tries.clear();
    }

    /** The peer of the connection. X-Forwarded-For is what anyone writes, so it is not read. */
    private static String address() {
        return RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes
                ? attributes.getRequest().getRemoteAddr()
                : "";
    }
}
