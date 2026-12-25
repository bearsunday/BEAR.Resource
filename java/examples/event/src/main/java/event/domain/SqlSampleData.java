package event.domain;

import java.time.Clock;
import java.util.List;
import java.util.Locale;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/** Makes the tables and fills an empty database. */
@Component
@Profile("!fake")
class SqlSampleData implements SampleData {
    private final JdbcClient jdbc;
    private final FakeData data;
    private final EventCommand events;
    private final ApplicationCommand applications;
    private final TransactionTemplate transaction;
    private final Clock clock;

    SqlSampleData(
            JdbcClient jdbc, FakeData data, EventCommand events, ApplicationCommand applications, TransactionTemplate transaction, Clock clock) {
        this.jdbc = jdbc;
        this.data = data;
        this.events = events;
        this.applications = applications;
        this.transaction = transaction;
        this.clock = clock;
        for (var statement : FakeData.schema().split(";")) {
            if (!statement.isBlank()) {
                jdbc.sql(statement).update();
            }
        }

        if (jdbc.sql("SELECT COUNT(*) FROM organizers").query(Integer.class).single() == 0) {
            reset();
        }
    }

    @Override
    public final void reset() {
        transaction.executeWithoutResult(status -> fill());
    }

    @Override
    public List<Person> people() {
        return data.people();
    }

    private void fill() {
        for (var table : List.of("applications", "events", "organizers")) {
            jdbc.sql("DELETE FROM " + table).update();
        }

        for (var row : data.organizers()) {
            jdbc.sql("INSERT INTO organizers (id, name, email, provider, subject) VALUES (?, ?, ?, ?, ?)")
                    .params(row.id(), row.name(), row.email(), row.provider(), row.subject())
                    .update();
        }

        var now = Timestamp.of(clock.instant());
        for (var event : data.events()) {
            events.add(event.eventId(), event.title(), event.startsAt(), event.endsAt(), event.place(), event.description(), event.capacity(), now);
            jdbc.sql("UPDATE events SET status = ?, taken = ? WHERE id = ?")
                    .params(event.status().name().toLowerCase(Locale.ROOT), event.taken(), event.eventId())
                    .update();
        }

        for (var row : data.applications()) {
            applications.add(row.applicationId(), row.eventId(), row.attendeeName(), row.email(), row.appliedAt());
        }
    }
}
