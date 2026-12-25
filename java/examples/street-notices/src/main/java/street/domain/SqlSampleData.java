package street.domain;

import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/** Fills an empty database, only when street.sample-data is true. */
@Component
@Profile("!fake")
@ConditionalOnBooleanProperty("street.sample-data")
class SqlSampleData implements SampleData {
    private final JdbcClient jdbc;
    private final TransactionTemplate transaction;
    private final NoticeCommand notices;
    private final NoticeShopCommand noticeShops;

    SqlSampleData(JdbcClient jdbc, TransactionTemplate transaction, NoticeCommand notices, NoticeShopCommand noticeShops) {
        this.jdbc = jdbc;
        this.transaction = transaction;
        this.notices = notices;
        this.noticeShops = noticeShops;
        if (jdbc.sql("SELECT COUNT(*) FROM shops").query(Integer.class).single() == 0) {
            reset();
        }
    }

    @Override
    public final void reset() {
        transaction.executeWithoutResult(status -> fill());
    }

    private void fill() {
        for (var table : new String[] {"notice_shops", "notices", "shops"}) {
            jdbc.sql("DELETE FROM " + table).update();
        }

        SampleRows.shops().forEach(shop -> jdbc.sql("INSERT INTO shops (id, name, intro) VALUES (?, ?, ?)")
                .params(shop.shopId(), shop.shopName(), shop.shopIntro()).update());
        SampleRows.notices().forEach(notice -> notices.add(notice.noticeId(), notice.title(), notice.body(), notice.postedAt()));
        SampleRows.links().forEach(link -> noticeShops.link(link.noticeId(), link.shopId()));
    }
}
