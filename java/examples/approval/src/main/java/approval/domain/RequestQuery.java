package approval.domain;

import bear.mediaquery.DbQuery;
import bear.mediaquery.Pager;
import bear.mediaquery.Pages;
import java.util.Optional;

public interface RequestQuery {
    @DbQuery(value = "request_item", factory = RequestFactory.class)
    Optional<Request> item(String requestId);

    /** Newest first. */
    @DbQuery("request_mine")
    @Pager(20)
    Pages<MyRequest> mine(int applicantId);

    /** Oldest submission first, without the approver's own. */
    @DbQuery("request_pending")
    @Pager(20)
    Pages<PendingRequest> pending(int approverId);
}
