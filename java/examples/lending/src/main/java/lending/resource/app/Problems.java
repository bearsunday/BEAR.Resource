package lending.resource.app;

import bear.resource.Resource;
import java.time.LocalDate;
import java.util.Map;
import lending.domain.Availability;
import lending.domain.Loan;

/** Why a request was refused. */
final class Problems {
    private Problems() {
    }

    static <T> Resource<T> equipmentNotFound(String equipmentId) {
        return Resource.notFound(Map.of("message", "その備品は見つかりません", "equipmentId", equipmentId));
    }

    /** Also for the loan of someone else: whether it exists is not told. */
    static <T> Resource<T> loanNotFound(String loanId) {
        return Resource.notFound(Map.of("message", "その貸し出しは見つかりません", "loanId", loanId));
    }

    static <T> Resource<T> badInput(String message) {
        return Resource.refused(400, Map.of("message", message));
    }

    static <T> Resource<T> backwards() {
        return badInput("返す日は、借りる日以降にしてください");
    }

    static <T> Resource<T> tooLong(int maxDays) {
        return badInput("この備品を借りられるのは %d 日までです".formatted(maxDays));
    }

    static <T> Resource<T> notReservable(String equipmentId, Availability availability) {
        return Resource.conflict(Map.of(
                "message", availability == Availability.BROKEN
                        ? "この備品は壊れているため、予約できません"
                        : "その期間は、もう予約か貸し出しが入っています",
                "equipmentId", equipmentId,
                "availability", availability));
    }

    static <T> Resource<T> borrowerIsLate(String cannot) {
        return Resource.conflict(Map.of("message", "返していない備品があるため、" + cannot + "。先に返してください"));
    }

    /** @param cannot what the state does not allow, as in "取り消せません" */
    static <T> Resource<T> notInThisState(Loan loan, LocalDate today, String cannot) {
        var reason = switch (loan.state(today)) {
            case RESERVED -> "借りる日が、まだ来ていません";
            case READY -> "まだ受け取っていません";
            case LAPSED -> "受け取らないまま、期間が過ぎました";
            case LENT -> "もう受け取っています";
            case OVERDUE -> "返す日が過ぎています";
            case RETURNED -> "もう返してあります";
            case CANCELLED -> "取り消してあります";
        };

        return because(loan, today, cannot + "（" + reason + "）");
    }

    static <T> Resource<T> because(Loan loan, LocalDate today, String message) {
        return Resource.conflict(Map.of("message", message, "loanId", loan.loanId(), "state", loan.state(today)));
    }
}
