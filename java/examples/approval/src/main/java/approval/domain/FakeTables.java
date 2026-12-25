package approval.domain;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/** The tables in memory, in the order of the rows. For one user at a time. */
@Component
@Profile("fake")
class FakeTables implements SampleData {
    final Map<Integer, FakeData.UserRow> users = new LinkedHashMap<>();
    final Map<String, FakeData.RequestRow> requests = new LinkedHashMap<>();
    final Map<String, FakeData.AttachmentRow> attachments = new LinkedHashMap<>();
    final Map<String, FakeData.DecisionRow> decisions = new LinkedHashMap<>();
    private final FakeData data;

    FakeTables(FakeData data) {
        this.data = data;
        reset();
    }

    @Override
    public final void reset() {
        users.clear();
        requests.clear();
        attachments.clear();
        decisions.clear();
        data.users().forEach(row -> users.put(row.id(), row));
        data.requests().forEach(row -> requests.put(row.requestId(), row));
        data.attachments().forEach(row -> attachments.put(row.attachmentId(), row));
        data.decisions().forEach(row -> decisions.put(row.decisionId(), row));
    }

    @Override
    public List<Person> people() {
        return data.people();
    }

    String nameOf(int userId) {
        return users.get(userId).name();
    }
}
