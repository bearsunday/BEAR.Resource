package sales.batch;

import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.mail.MailSender;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.util.Assert;

@Configuration
class NoticeMailerConfiguration {
    /** By mail when spring.mail.host is set, or else to the log. */
    @Bean
    NoticeMailer noticeMailer(ObjectProvider<MailSender> senders, SalesProperties properties) {
        var sender = senders.getIfAvailable();

        return sender == null ? log() : mail(sender, properties);
    }

    private static NoticeMailer log() {
        var log = LoggerFactory.getLogger(NoticeMailer.class);

        return (subject, body) -> log.info("{}\n{}", subject, body);
    }

    static NoticeMailer mail(MailSender sender, SalesProperties properties) {
        Assert.hasText(properties.noticeTo(), "sales.notice-to is needed to send mail");
        Assert.hasText(properties.noticeFrom(), "sales.notice-from is needed to send mail");

        return (subject, body) -> {
            var message = new SimpleMailMessage();
            message.setFrom(properties.noticeFrom());
            message.setTo(properties.noticeTo());
            message.setSubject(subject);
            message.setText(body);
            sender.send(message);
        };
    }
}
