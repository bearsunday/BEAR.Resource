package event.domain;

import bear.mediaquery.DbQuery;
import bear.mediaquery.Pager;
import bear.mediaquery.Pages;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface EventQuery {
    /** In any status, a draft too. */
    @DbQuery("event_item")
    Optional<Event> item(String eventId);

    /** Published or closed and not started, nearest first. */
    @DbQuery("event_upcoming")
    List<Event> upcoming(Instant now);

    /** Everything, latest start first. */
    @DbQuery("event_all")
    @Pager(20)
    Pages<Event> all();
}
