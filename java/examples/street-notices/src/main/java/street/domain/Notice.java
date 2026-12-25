package street.domain;

import java.time.Instant;

public record Notice(String noticeId, String title, String body, Instant postedAt) {
}
