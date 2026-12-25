package clinic.domain;

import java.util.List;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Component
@Profile("fake")
class FakeDoctors implements DoctorQuery {
    private final FakeData data;

    FakeDoctors(FakeData data) {
        this.data = data;
    }

    @Override
    public List<Doctor> list() {
        return data.doctors();
    }
}
