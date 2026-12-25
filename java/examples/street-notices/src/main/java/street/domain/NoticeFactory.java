package street.domain;

import bear.mediaquery.RowFactory;
import java.time.Instant;

final class NoticeFactory implements RowFactory<NoticeFactory.Row, Notice> {
    record Row(String id, String title, String body, Instant postedAt) {
    }

    @Override
    public Notice create(Row row) {
        return new Notice(row.id(), row.title(), row.body(), row.postedAt());
    }
}
