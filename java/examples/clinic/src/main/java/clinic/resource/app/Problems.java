package clinic.resource.app;

import bear.resource.Resource;
import clinic.domain.Booking;
import java.time.LocalDate;
import java.util.Map;

/** Why a request was refused. */
final class Problems {
    private Problems() {
    }

    static <T> Resource<T> bookingNotFound() {
        return Resource.notFound(Map.of("message", "その予約は見つかりません"));
    }

    static <T> Resource<T> doctorNotFound() {
        return Resource.notFound(Map.of("message", "その医師はいません"));
    }

    static <T> Resource<T> outOfHours(LocalDate date, String time) {
        return Resource.refused(400, Map.of("message", "診療時間ではありません", "date", date, "time", time));
    }

    static <T> Resource<T> taken(LocalDate date, String time) {
        return slot(date, time, "その時間は、もう埋まっています。ほかの時間を選んでください");
    }

    static <T> Resource<T> slot(LocalDate date, String time, String message) {
        return Resource.conflict(Map.of("message", message, "date", date, "time", time));
    }

    static <T> Resource<T> state(Booking booking, String message) {
        return Resource.conflict(Map.of("message", message, "bookingId", booking.bookingId(), "status", booking.status()));
    }
}
