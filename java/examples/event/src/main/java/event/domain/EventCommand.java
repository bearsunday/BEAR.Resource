package event.domain;

import bear.mediaquery.DbQuery;
import java.time.Instant;
import org.jspecify.annotations.Nullable;

/** Every change names the states it starts from, and answers 0 when the event was in none of them. */
public interface EventCommand {
    /** A new draft without applications. */
    @DbQuery("event_add")
    void add(
            String eventId, String title, Instant startsAt, Instant endsAt, String place, String description, int capacity, String createdAt);

    /**
     * Not a cancelled or a started event, not the time of one that is no draft, and not a capacity below the
     * applications. A null field keeps its value.
     */
    @DbQuery("event_update")
    int update(
            String eventId,
            @Nullable String title,
            @Nullable Instant startsAt,
            @Nullable Instant endsAt,
            @Nullable String place,
            @Nullable String description,
            @Nullable Integer capacity,
            Instant now);

    /** Only a draft. */
    @DbQuery("event_delete")
    int delete(String eventId);

    /** Only a draft that starts after now and not after the last moment. */
    @DbQuery("event_publish")
    int publish(String eventId, Instant now, Instant oneYearLater);

    /** Only a published event that has not started. */
    @DbQuery("event_close")
    int close(String eventId, Instant now);

    /** Only a published or a closed event that has not started. */
    @DbQuery("event_cancel")
    int cancel(String eventId, Instant now);

    /** Takes one seat, when the event takes applications and a seat is left. */
    @DbQuery("event_take")
    int take(String eventId, Instant now);

    /** Gives one seat back. */
    @DbQuery("event_release")
    int release(String eventId);
}
