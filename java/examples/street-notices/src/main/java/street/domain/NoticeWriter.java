package street.domain;

import java.time.Instant;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Writes a notice and its shops together. Each write is one transaction. */
@Component
@Transactional
public class NoticeWriter {
    private final NoticeCommand notices;
    private final NoticeShopCommand shops;

    NoticeWriter(NoticeCommand notices, NoticeShopCommand shops) {
        this.notices = notices;
        this.shops = shops;
    }

    public void add(String noticeId, NoticeInput input, Instant postedAt) {
        notices.add(noticeId, input.title(), input.body(), postedAt);
        input.shopIds().forEach(shopId -> shops.link(noticeId, shopId));
    }

    /** @return false, with nothing written, when there is no such notice */
    public boolean update(String noticeId, NoticeInput input) {
        if (notices.update(noticeId, input.title(), input.body()) == 0) {
            return false;
        }

        shops.clear(noticeId);
        input.shopIds().forEach(shopId -> shops.link(noticeId, shopId));

        return true;
    }

    public void delete(String noticeId) {
        notices.delete(noticeId);
    }
}
