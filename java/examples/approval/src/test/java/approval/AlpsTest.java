package approval;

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
                .except("MyRequestList has empty, and requestList.json does not", "A sentence of the screen; the API answers an empty list")
                .except("ApprovalInbox has empty, and approvalInbox.json does not", "A sentence of the screen; the API answers an empty list")
                .except("Request has attachment, and request.json does not", "The design has one attachment and the application has a list of them")
                .except("Review has attachment, and review.json does not", "The design has one attachment and the application has a list of them")
                .except("request.json has fileName, and Request does not", "The design forgot it")
                .except("request.json has mediaType, and Request does not", "The design forgot it")
                .except("review.json has fileName, and Review does not", "The design forgot it")
                .except("review.json has mediaType, and Review does not", "The design forgot it")
                .verify();
    }
}
