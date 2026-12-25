package approval.resource.app;

import approval.domain.Request;
import bear.resource.Resource;
import java.util.Map;

/** Why a request was refused. */
final class Problems {
    private static final String NOT_FOUND = "その稟議は見つかりません";

    private Problems() {
    }

    /** Also for a request the user may not see: whether it exists is not told. */
    static <T> Resource<T> requestNotFound(String requestId) {
        return Resource.notFound(Map.of("message", NOT_FOUND, "requestId", requestId));
    }

    static <T> Resource<T> attachmentNotFound(String attachmentId) {
        return Resource.notFound(Map.of("message", NOT_FOUND, "attachmentId", attachmentId));
    }

    /** @param cannot what the state does not allow, as in "直せません" */
    static <T> Resource<T> notInThisState(Request request, String cannot) {
        var state = switch (request.status()) {
            case DRAFT -> "下書き";
            case SUBMITTED -> "提出済み";
            case APPROVED -> "承認済み";
            case REJECTED -> "却下済み";
            case RETURNED -> "差し戻し済み";
            case WITHDRAWN -> "取り下げ済み";
        };

        return Resource.conflict(Map.of(
                "message", "この稟議は、今の状態ではできません（%sなので%s）".formatted(state, cannot),
                "requestId", request.requestId(),
                "status", request.status()));
    }

    static <T> Resource<T> submittedAgain(String requestId) {
        return Resource.conflict(Map.of("message", "この稟議は出し直されました。開き直して確かめてください", "requestId", requestId));
    }

    static <T> Resource<T> attachmentsAreFull(String requestId) {
        return Resource.conflict(Map.of("message", "添えられる資料は 5 つまでです", "requestId", requestId));
    }

    static <T> Resource<T> badFile(String message) {
        return Resource.refused(400, Map.of("message", message));
    }
}
