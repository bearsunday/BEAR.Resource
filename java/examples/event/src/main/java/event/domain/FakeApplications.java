package event.domain;

import static java.util.Comparator.comparing;

import event.domain.FakeData.ApplicationRow;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Component;

@Component
@Profile("fake")
class FakeApplications implements ApplicationQuery, ApplicationCommand {
    private final FakeTables tables;

    FakeApplications(FakeTables tables) {
        this.tables = tables;
    }

    @Override
    public Optional<Application> item(String applicationId) {
        return Optional.ofNullable(tables.applications.get(applicationId)).map(row -> {
            var event = Objects.requireNonNull(tables.events.get(row.eventId()));

            return new Application(
                    applicationId, row.eventId(), row.attendeeName(), row.email(), row.appliedAt(), event.title(), event.startsAt(),
                    event.endsAt(), event.place(), event.capacity(), event.taken(), event.status());
        });
    }

    @Override
    public List<String> byEmail(String eventId, String email) {
        return tables.applications.values().stream()
                .filter(row -> row.eventId().equals(eventId) && row.email().equals(email))
                .map(ApplicationRow::applicationId)
                .toList();
    }

    @Override
    public List<Applicant> list(String eventId) {
        return tables.applications.values().stream()
                .filter(row -> row.eventId().equals(eventId))
                .sorted(comparing(ApplicationRow::appliedAt).thenComparing(ApplicationRow::applicationId))
                .map(row -> new Applicant(row.attendeeName(), row.email(), row.appliedAt()))
                .toList();
    }

    @Override
    public void add(String applicationId, String eventId, String attendeeName, String email, String appliedAt) {
        if (!byEmail(eventId, email).isEmpty()) {
            throw new DuplicateKeyException("uq_applications_event_email");
        }

        tables.applications.put(applicationId, new ApplicationRow(applicationId, eventId, attendeeName, email, appliedAt));
    }

    @Override
    public int delete(String applicationId) {
        return tables.applications.remove(applicationId) == null ? 0 : 1;
    }
}
