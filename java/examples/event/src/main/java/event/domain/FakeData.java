package event.domain;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/**
 * The Fake data: the memory and the database both start from it. The days in the files are counted from today, so that
 * the events to come stay events to come.
 */
@Component
class FakeData {
    private static final ZoneId JAPAN = ZoneId.of("Asia/Tokyo");
    private final JsonMapper json = JsonMapper.shared();
    private final Clock clock;

    FakeData(Clock clock) {
        this.clock = clock;
    }

    record OrganizerRow(int id, String name, String email, @Nullable String provider, @Nullable String subject) {
    }

    record ApplicationRow(String applicationId, String eventId, String attendeeName, String email, String appliedAt) {
    }

    private record EventLine(
            String eventId, String title, int day, String from, String to, String place, String description, int capacity, EventStatus status) {
    }

    private record ApplicationLine(String applicationId, String eventId, String attendeeName, String email, int day, String at) {
    }

    List<OrganizerRow> organizers() {
        return load("fake/organizer.jsonl", OrganizerRow.class);
    }

    List<SampleData.Person> people() {
        return organizers().stream().map(row -> new SampleData.Person(row.id(), row.name(), row.email())).toList();
    }

    List<ApplicationRow> applications() {
        return load("fake/application.jsonl", ApplicationLine.class).stream()
                .map(line -> new ApplicationRow(
                        line.applicationId(), line.eventId(), line.attendeeName(), line.email(), Timestamp.of(at(line.day(), line.at()))))
                .toList();
    }

    List<Event> events() {
        var applications = applications();

        return load("fake/event.jsonl", EventLine.class).stream()
                .map(line -> new Event(
                        line.eventId(), line.title(), at(line.day(), line.from()), at(line.day(), line.to()), line.place(), line.description(),
                        line.capacity(), (int) applications.stream().filter(row -> row.eventId().equals(line.eventId())).count(), line.status()))
                .toList();
    }

    private Instant at(int day, String time) {
        return LocalDate.now(clock.withZone(JAPAN)).plusDays(day).atTime(LocalTime.parse(time)).atZone(JAPAN).toInstant();
    }

    private static String read(String path) {
        try {
            return new ClassPathResource(path).getContentAsString(StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private <T> List<T> load(String path, Class<T> type) {
        return read(path).lines().map(line -> json.readValue(line, type)).toList();
    }

    static String schema() {
        return read("schema.sql");
    }
}
