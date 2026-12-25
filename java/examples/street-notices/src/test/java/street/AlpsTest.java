package street;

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
                .state("NoticeFeed", "app://self/notice-feed")
                .except("goNoticeFeed is a transition, and no @Link has the rel", "The homepage of another site reads the feed: no screen leads there")
                .except("NoticeList has empty, and noticeList.json does not", "A sentence of the screen; the API answers an empty list")
                .except("Shop has empty, and shop.json does not", "A sentence of the screen; the API answers an empty list")
                .except("OfficeNoticeList has empty, and officeNoticeList.json does not", "A sentence of the screen; the API answers an empty list")
                .except("NoticeList has wholeStreet, and noticeList.json does not", "Words of the screen; the API answers no shops")
                .except("Notice has wholeStreet, and notice.json does not", "Words of the screen; the API answers no shops")
                .except("OfficeNoticeList has wholeStreet, and officeNoticeList.json does not", "Words of the screen; the API answers no shops")
                .except("embed:shopNoticeIds has noticeIds, and Shop does not", "Embedded for the cache, which forgets the shop with any of its notices; no reader needs it")
                .verify();
    }
}
