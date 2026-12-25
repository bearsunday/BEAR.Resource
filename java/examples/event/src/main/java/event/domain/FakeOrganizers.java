package event.domain;

import event.domain.FakeData.OrganizerRow;
import java.util.Optional;
import java.util.function.Predicate;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Component
@Profile("fake")
class FakeOrganizers implements OrganizerQuery, OrganizerCommand {
    private final FakeTables tables;

    FakeOrganizers(FakeTables tables) {
        this.tables = tables;
    }

    @Override
    public Optional<Organizer> bySubject(String provider, String subject) {
        return find(row -> provider.equals(row.provider()) && subject.equals(row.subject()));
    }

    @Override
    public Optional<Organizer> byEmail(String email) {
        return find(row -> row.email().equals(email) && row.subject() == null);
    }

    @Override
    public int bind(int organizerId, String provider, String subject) {
        var row = tables.organizers.get(organizerId);
        if (row == null || row.subject() != null) {
            return 0;
        }

        tables.organizers.put(organizerId, new OrganizerRow(organizerId, row.name(), row.email(), provider, subject));

        return 1;
    }

    private Optional<Organizer> find(Predicate<OrganizerRow> condition) {
        return tables.organizers.values().stream().filter(condition).map(row -> new Organizer(row.id(), row.name())).findFirst();
    }
}
