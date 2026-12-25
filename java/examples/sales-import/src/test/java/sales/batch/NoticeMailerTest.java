package sales.batch;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import org.junit.jupiter.api.Test;
import org.springframework.mail.MailSender;
import org.springframework.mail.SimpleMailMessage;

class NoticeMailerTest {
    private final ArrayList<SimpleMailMessage> sent = new ArrayList<>();
    private final MailSender sender = new MailSender() {
        @Override
        public void send(SimpleMailMessage... messages) {
            sent.addAll(java.util.List.of(messages));
        }
    };

    @Test
    void theNoticeGoesToTheOneAddress() {
        NoticeMailerConfiguration.mail(sender, new SalesProperties("to@example.com", "from@example.com", "")).send("件名", "本文");

        assertThat(sent).singleElement().satisfies(mail -> {
            assertThat(mail.getTo()).containsExactly("to@example.com");
            assertThat(mail.getFrom()).isEqualTo("from@example.com");
            assertThat(mail.getSubject()).isEqualTo("件名");
        });
    }

    @Test
    void mailWithoutAnAddressDoesNotStart() {
        assertThatThrownBy(() -> NoticeMailerConfiguration.mail(sender, new SalesProperties("", "from@example.com", "")))
                .hasMessageContaining("sales.notice-to");
    }
}
