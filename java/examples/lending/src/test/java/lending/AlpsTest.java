package lending;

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
                .except("equipment.json has overdue, and Equipment does not", "The design forgot it")
                .except("goEquipment takes startOn, and the @Link of app://self/equipment does not say it", "The form for another period has it")
                .except("goEquipment takes endOn, and the @Link of app://self/equipment does not say it", "The form for another period has it")
                .except("goEquipment takes startOn, and the @Link of app://self/loan does not say it", "The dates are those of the loan, not of a search")
                .except("goEquipment takes endOn, and the @Link of app://self/loan does not say it", "The dates are those of the loan, not of a search")
                .except("goEquipmentList takes category, and the @Link of app://self/equipment does not say it", "The list is of every kind, not of the kind of this one")
                .verify();
    }
}
