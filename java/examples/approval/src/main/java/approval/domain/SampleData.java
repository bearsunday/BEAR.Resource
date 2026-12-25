package approval.domain;

import java.util.List;

/** The Fake data as the state the application starts with. */
public interface SampleData {
    /** Starts again from the Fake data. */
    void reset();

    /** The people of the Fake data, whom the development sign-in offers. */
    List<Person> people();

    record Person(int id, String name, boolean isApprover, String email) {
    }
}
