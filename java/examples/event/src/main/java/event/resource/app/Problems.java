package event.resource.app;

import bear.resource.Resource;
import event.domain.Availability;
import event.domain.Event;
import java.time.Instant;
import java.util.Map;

/** Why a request was refused. */
final class Problems {
    private Problems() {
    }

    /** For an attendee also a draft: whether it exists is not told. */
    static <T> Resource<T> eventNotFound(String eventId) {
        return Resource.notFound(Map.of("message", "そのイベントは見つかりません", "eventId", eventId));
    }

    static <T> Resource<T> linkNotUsable() {
        return Resource.notFound(Map.of("message", "このリンクは使えません"));
    }

    static <T> Resource<T> linkExpired() {
        return Resource.refused(410, Map.of("message", "イベントが始まったため、このリンクは使えません"));
    }

    static <T> Resource<T> applicationCancelled() {
        return Resource.refused(410, Map.of("message", "この申込は取り消されています"));
    }

    static <T> Resource<T> notTakingApplications(String eventId, Availability availability) {
        var reason = switch (availability) {
            // Open again by now: a seat came back after the last one was refused
            case OPEN, FULL -> "満席です";
            case CLOSED -> "申込は締め切られました";
            case STARTED -> "イベントは始まっています";
            case CANCELLED -> "イベントは中止になりました";
        };

        return Resource.conflict(Map.of(
                "message", "このイベントは申込を受け付けていません（%s）".formatted(reason),
                "eventId", eventId,
                "availability", availability == Availability.OPEN ? Availability.FULL : availability));
    }

    static <T> Resource<T> alreadyApplied(String eventId) {
        return Resource.conflict(Map.of("message", "このメールアドレスでは、もう申し込まれています。申込の控えから確かめてください", "eventId", eventId));
    }

    static <T> Resource<T> tooManyApplications() {
        return Resource.refused(429, Map.of("message", "申込が続いたため、しばらく受け付けません。時間をおいてから申し込んでください"));
    }

    /** @param cannot what the state does not allow, as in "直せません" */
    static <T> Resource<T> notInThisState(Event event, Instant now, String cannot) {
        var state = switch (event.status()) {
            case DRAFT -> event.hasStarted(now) ? "始まる日時が過ぎたので" : "下書きなので";
            case PUBLISHED -> event.hasStarted(now) ? "始まったので" : "公開したので";
            case CLOSED -> event.hasStarted(now) ? "始まったので" : "締め切ったので";
            case CANCELLED -> "中止したので";
        };

        return because(event, state + cannot);
    }

    static <T> Resource<T> because(Event event, String reason) {
        return Resource.conflict(Map.of(
                "message", "このイベントは、今の状態ではできません（%s）".formatted(reason),
                "eventId", event.eventId(),
                "status", event.status()));
    }

    static <T> Resource<T> belowTheApplications(Event event) {
        return Resource.conflict(Map.of(
                "message", "定員を、今の申込の数より少なくできません（今の申込は %d 件）".formatted(event.taken()),
                "eventId", event.eventId(),
                "status", event.status(),
                "applicationCount", event.taken()));
    }

    static <T> Resource<T> badInput(String message) {
        return Resource.refused(400, Map.of("message", message));
    }
}
