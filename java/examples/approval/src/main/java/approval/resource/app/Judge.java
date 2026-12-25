package approval.resource.app;

import approval.domain.CurrentUser;
import approval.domain.DecisionCommand;
import approval.domain.IdGenerator;
import approval.domain.Request;
import approval.domain.RequestCommand;
import approval.domain.RequestQuery;
import approval.domain.RequestStatus;
import approval.domain.Timestamp;
import approval.domain.Verdict;
import bear.resource.Resource;
import java.util.Optional;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** What approving, rejecting and returning have in common. */
@Component
class Judge {
    private final RequestQuery requests;
    private final RequestCommand command;
    private final DecisionCommand decisions;
    private final CurrentUser currentUser;
    private final IdGenerator ids;
    private final Timestamp timestamp;

    Judge(
            RequestQuery requests,
            RequestCommand command,
            DecisionCommand decisions,
            CurrentUser currentUser,
            IdGenerator ids,
            Timestamp timestamp) {
        this.requests = requests;
        this.command = command;
        this.decisions = decisions;
        this.currentUser = currentUser;
        this.ids = ids;
        this.timestamp = timestamp;
    }

    /**
     * Moves the submission the approver saw and records the decision, both or neither.
     *
     * @param cannot what is said of a state that does not allow it
     */
    @Transactional(propagation = Propagation.MANDATORY)
    Resource<Void> decide(Verdict verdict, String requestId, String submittedAt, @Nullable String comment, String cannot) {
        if (open(requestId).isEmpty()) {
            return Problems.requestNotFound(requestId);
        }

        var approverId = currentUser.get().id();
        if (command.decide(requestId, verdict.status(), submittedAt, approverId) == 0) {
            return refusal(verdict, requestId, submittedAt, cannot);
        }

        decisions.add(ids.next(), requestId, approverId, verdict, comment, timestamp.now());

        return Resource.seeOther("/inbox");
    }

    private Resource<Void> refusal(Verdict verdict, String requestId, String submittedAt, String cannot) {
        var now = open(requestId);
        if (now.isEmpty()) {
            return Problems.requestNotFound(requestId);
        }

        var request = now.get();
        if (!submittedAt.equals(request.submittedAt())) {
            return Problems.submittedAgain(requestId);
        }

        return request.status() == verdict.status()
                ? Resource.seeOther("/inbox")
                : Problems.notInThisState(request, cannot);
    }

    /** One's own request and a draft are as good as not there. */
    private Optional<Request> open(String requestId) {
        return requests.item(requestId)
                .filter(request -> !request.isOf(currentUser.get()) && request.status() != RequestStatus.DRAFT);
    }
}
