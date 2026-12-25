package sales.batch;

/** Sends a notice to the manager, once. */
@FunctionalInterface
public interface NoticeMailer {
    void send(String subject, String body);
}
