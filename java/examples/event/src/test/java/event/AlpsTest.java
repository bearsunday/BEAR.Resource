package event;

import bear.resource.ResourceRegistry;
import bear.resource.story.AlpsContract;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
@ActiveProfiles("fake")
class AlpsTest {
    @Autowired
    private ResourceRegistry registry;

    @Test
    void theApplicationIsWhatTheDesignSays() {
        new AlpsContract(registry)
                .except("organizerEventList.json has lastPage, and OrganizerEventList does not", "The design forgot it")
                .verify();
    }
}
