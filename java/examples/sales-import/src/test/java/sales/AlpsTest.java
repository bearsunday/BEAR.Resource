package sales;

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
                .except("ImportList has empty, and importList.json does not", "A sentence of the screen; the API answers an empty list")
                .except("Import has empty, and import.json does not", "A sentence of the screen; the API answers an empty list")
                .except("MonthList has empty, and monthList.json does not", "A sentence of the screen; the API answers an empty list")
                .verify();
    }
}
