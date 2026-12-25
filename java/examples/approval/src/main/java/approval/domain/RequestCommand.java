package approval.domain;

import bear.mediaquery.DbQuery;
import org.jspecify.annotations.Nullable;

/** Every change names the states it starts from, and answers 0 when the request was in none of them. */
public interface RequestCommand {
    /** A new draft. */
    @DbQuery("request_add")
    void add(String requestId, int applicantId, String title, String body, int amount, String createdAt);

    /** Only a draft or a returned request. A null field keeps its value. */
    @DbQuery("request_update")
    int update(String requestId, @Nullable String title, @Nullable String body, @Nullable Integer amount);

    /** Only a draft, together with its attachments. */
    @DbQuery("request_delete")
    int delete(String requestId);

    /** Only a draft or a returned request. */
    @DbQuery("request_submit")
    int submit(String requestId, String submittedAt);

    /** Only a submitted or a returned request. */
    @DbQuery("request_withdraw")
    int withdraw(String requestId);

    /** Only the submission the approver saw, and never the approver's own. */
    @DbQuery("request_decide")
    int decide(String requestId, RequestStatus status, String submittedAt, int approverId);
}
