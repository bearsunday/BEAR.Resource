package event.domain;

import static java.util.Comparator.comparing;

import bear.mediaquery.Pages;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.function.UnaryOperator;
import org.jspecify.annotations.Nullable;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Component
@Profile("fake")
class FakeEvents implements EventQuery, EventCommand {
    private final FakeTables tables;

    FakeEvents(FakeTables tables) {
        this.tables = tables;
    }

    @Override
    public Optional<Event> item(String eventId) {
        return Optional.ofNullable(tables.events.get(eventId));
    }

    @Override
    public List<Event> upcoming(Instant now) {
        return tables.events.values().stream()
                .filter(event -> isPublic(event) && !event.hasStarted(now))
                .sorted(comparing(Event::startsAt).thenComparing(Event::eventId))
                .toList();
    }

    @Override
    public Pages<Event> all() {
        return Pages.of(tables.events.values().stream()
                .sorted(comparing(Event::startsAt).reversed().thenComparing(Event::eventId))
                .toList(), 20);
    }

    @Override
    public void add(
            String eventId, String title, Instant startsAt, Instant endsAt, String place, String description, int capacity, String createdAt) {
        tables.events.put(eventId, new Event(eventId, title, startsAt, endsAt, place, description, capacity, 0, EventStatus.DRAFT));
    }

    @Override
    public int update(
            String eventId,
            @Nullable String title,
            @Nullable Instant startsAt,
            @Nullable Instant endsAt,
            @Nullable String place,
            @Nullable String description,
            @Nullable Integer capacity,
            Instant now) {
        return change(
                eventId,
                event -> event.status() != EventStatus.CANCELLED
                        && !event.hasStarted(now)
                        && (event.isDraft() || or(startsAt, event.startsAt()).equals(event.startsAt()) && or(endsAt, event.endsAt()).equals(event.endsAt()))
                        && event.taken() <= or(capacity, event.capacity()),
                event -> new Event(
                        eventId, or(title, event.title()), or(startsAt, event.startsAt()), or(endsAt, event.endsAt()), or(place, event.place()),
                        or(description, event.description()), or(capacity, event.capacity()), event.taken(), event.status()));
    }

    @Override
    public int delete(String eventId) {
        return item(eventId).filter(Event::isDraft).map(event -> tables.events.remove(eventId)).isPresent() ? 1 : 0;
    }

    @Override
    public int publish(String eventId, Instant now, Instant oneYearLater) {
        return change(
                eventId,
                event -> event.isDraft() && !event.hasStarted(now) && !event.startsAt().isAfter(oneYearLater),
                event -> with(event, EventStatus.PUBLISHED, event.taken()));
    }

    @Override
    public int close(String eventId, Instant now) {
        return change(
                eventId,
                event -> event.status() == EventStatus.PUBLISHED && !event.hasStarted(now),
                event -> with(event, EventStatus.CLOSED, event.taken()));
    }

    @Override
    public int cancel(String eventId, Instant now) {
        return change(
                eventId, event -> isPublic(event) && !event.hasStarted(now), event -> with(event, EventStatus.CANCELLED, event.taken()));
    }

    @Override
    public int take(String eventId, Instant now) {
        return change(
                eventId, event -> event.availability(now) == Availability.OPEN, event -> with(event, event.status(), event.taken() + 1));
    }

    @Override
    public int release(String eventId) {
        return change(eventId, event -> event.taken() > 0, event -> with(event, event.status(), event.taken() - 1));
    }

    private int change(String eventId, Predicate<Event> condition, UnaryOperator<Event> change) {
        var event = tables.events.get(eventId);
        if (event == null || !condition.test(event)) {
            return 0;
        }

        tables.events.put(eventId, change.apply(event));

        return 1;
    }

    private static boolean isPublic(Event event) {
        return event.status() == EventStatus.PUBLISHED || event.status() == EventStatus.CLOSED;
    }

    private static Event with(Event event, EventStatus status, int taken) {
        return new Event(
                event.eventId(), event.title(), event.startsAt(), event.endsAt(), event.place(), event.description(), event.capacity(), taken, status);
    }

    private static <T> T or(@Nullable T value, T kept) {
        return value == null ? kept : value;
    }
}
