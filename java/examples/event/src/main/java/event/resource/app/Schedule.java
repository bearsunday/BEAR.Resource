package event.resource.app;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Optional;

/** The rules between the start and the end of an event, which a schema cannot say. */
final class Schedule {
    private static final ZoneId JAPAN = ZoneId.of("Asia/Tokyo");
    private static final long STEP = Duration.ofMinutes(15).toSeconds();

    private Schedule() {
    }

    /** What is wrong, in a sentence. */
    static Optional<String> problem(Instant startsAt, Instant endsAt) {
        if (!isOnAStep(startsAt) || !isOnAStep(endsAt)) {
            return Optional.of("日時は 15 分刻みにしてください");
        }

        if (!endsAt.isAfter(startsAt)) {
            return Optional.of("終わる日時は始まる日時より後にしてください");
        }

        if (!startsAt.atZone(JAPAN).toLocalDate().equals(endsAt.atZone(JAPAN).toLocalDate())) {
            return Optional.of("終わる日時は始まる日時と同じ日にしてください");
        }

        return Optional.empty();
    }

    private static boolean isOnAStep(Instant time) {
        return time.getNano() == 0 && time.getEpochSecond() % STEP == 0;
    }
}
