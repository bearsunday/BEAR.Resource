package street.resource.app;

import static java.util.stream.Collectors.groupingBy;

import java.time.Instant;
import java.util.List;
import org.springframework.stereotype.Component;
import street.domain.Notice;
import street.domain.NoticeShop;
import street.domain.NoticeShopQuery;

/** The notices of a list, each with its shops, which one query reads for all of them. */
@Component
class NoticeRows {
    record Row(String noticeId, String title, Instant postedAt, List<ShopRef> shops) {
    }

    private final NoticeShopQuery noticeShops;

    NoticeRows(NoticeShopQuery noticeShops) {
        this.noticeShops = noticeShops;
    }

    List<Row> of(List<Notice> notices) {
        if (notices.isEmpty()) {
            return List.of();
        }

        var shops = noticeShops.list(notices.stream().map(Notice::noticeId).toList()).stream().collect(groupingBy(NoticeShop::noticeId));

        return notices.stream()
                .map(notice -> new Row(
                        notice.noticeId(), notice.title(), notice.postedAt(),
                        ShopRef.ofNotice(shops.getOrDefault(notice.noticeId(), List.of()))))
                .toList();
    }
}
