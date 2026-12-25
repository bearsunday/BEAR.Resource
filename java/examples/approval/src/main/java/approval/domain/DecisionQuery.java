package approval.domain;

import bear.mediaquery.DbQuery;
import java.util.List;
import java.util.Optional;

public interface DecisionQuery {
    /** Oldest first. */
    @DbQuery(value = "decision_list", factory = DecisionFactory.class)
    List<Decision> list(String requestId);

    @DbQuery(value = "decision_last", factory = DecisionFactory.class)
    Optional<Decision> last(String requestId);
}
