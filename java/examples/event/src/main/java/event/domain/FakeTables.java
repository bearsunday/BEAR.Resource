package event.domain;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/** The tables in memory, in the order of the rows. For one user at a time. */
@Component
@Profile("fake")
class FakeTables implements SampleData {
    final Map<Integer, FakeData.OrganizerRow> organizers = new LinkedHashMap<>();
    final Map<String, Event> events = new LinkedHashMap<>();
    final Map<String, FakeData.ApplicationRow> applications = new LinkedHashMap<>();
    private final FakeData data;

    FakeTables(FakeData data) {
        this.data = data;
        reset();
    }

    @Override
    public final void reset() {
        organizers.clear();
        events.clear();
        applications.clear();
        data.organizers().forEach(row -> organizers.put(row.id(), row));
        data.events().forEach(event -> events.put(event.eventId(), event));
        data.applications().forEach(row -> applications.put(row.applicationId(), row));
    }

    @Override
    public List<Person> people() {
        return data.people();
    }
}
