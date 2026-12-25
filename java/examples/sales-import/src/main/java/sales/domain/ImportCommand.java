package sales.domain;

import bear.mediaquery.DbQuery;
import java.time.Instant;

public interface ImportCommand {
    /** Adds a waiting import. */
    @DbQuery("import_add")
    void add(String importId, String fileName, Instant uploadedAt);

    /** Starts an import that waits, or starts again one that was cut off. */
    @DbQuery("import_start")
    int start(String importId);

    /** Finishes a running import, and no other. */
    @DbQuery("import_finish")
    int finish(String importId);

    /** Deletes a finished import, and no other. */
    @DbQuery("import_cancel")
    int cancel(String importId);
}
