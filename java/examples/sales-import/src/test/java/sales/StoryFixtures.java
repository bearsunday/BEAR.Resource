package sales;

import bear.resource.UploadedFile;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.core.io.ClassPathResource;
import sales.batch.NoticeMailer;
import sales.domain.IdGenerator;

/** The time, the ids and the mailbox of the stories. */
@TestConfiguration
class StoryFixtures {
    static final String HEADER = "売上日,レシート番号,明細番号,商品名,数量,金額\n";

    static UploadedFile fixture(String name) {
        try {
            return new UploadedFile(name, "text/csv", new ClassPathResource("fixtures/" + name).getContentAsByteArray());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    static UploadedFile csv(String rows) {
        return new UploadedFile("sales.csv", "text/csv", (HEADER + rows).getBytes(StandardCharsets.UTF_8));
    }

    @Bean
    @Primary
    MovingClock movingClock() {
        return new MovingClock();
    }

    @Bean
    @Primary
    SequentialIds sequentialIds() {
        return new SequentialIds();
    }

    @Bean
    @Primary
    Mailbox mailbox() {
        return new Mailbox();
    }

    /** Each look at the clock is a minute later. */
    static final class MovingClock extends Clock {
        private Instant now = Instant.parse("2026-12-18T01:00:00Z");

        void reset() {
            now = Instant.parse("2026-12-18T01:00:00Z");
        }

        @Override
        public Instant instant() {
            now = now.plusSeconds(60);

            return now;
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            throw new UnsupportedOperationException();
        }
    }

    static final class SequentialIds implements IdGenerator {
        private int count;

        @Override
        public String next() {
            return "00000000-0000-4000-8000-%012d".formatted(++count);
        }

        void reset() {
            count = 0;
        }
    }

    record Mail(String subject, String body) {
    }

    static final class Mailbox implements NoticeMailer {
        final List<Mail> mails = new ArrayList<>();
        boolean down;

        @Override
        public void send(String subject, String body) {
            if (down) {
                throw new IllegalStateException("The mail server is down");
            }

            mails.add(new Mail(subject, body));
        }

        void reset() {
            mails.clear();
            down = false;
        }
    }
}
