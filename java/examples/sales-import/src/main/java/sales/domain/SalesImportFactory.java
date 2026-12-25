package sales.domain;

import bear.mediaquery.RowFactory;
import java.time.Instant;
import org.jspecify.annotations.Nullable;

final class SalesImportFactory implements RowFactory<SalesImportFactory.Row, SalesImport> {
    record Row(
            String id,
            String fileName,
            Instant uploadedAt,
            ImportStatus status,
            @Nullable Integer importedCount,
            @Nullable Integer duplicateCount,
            @Nullable Integer failedCount) {
    }

    /** import_item counts in every status, so the counts of an unfinished import are dropped here. */
    @Override
    public SalesImport create(Row row) {
        var finished = row.status() == ImportStatus.FINISHED;

        return new SalesImport(
                row.id(),
                row.fileName(),
                row.uploadedAt(),
                row.status(),
                finished ? row.importedCount() : null,
                finished ? row.duplicateCount() : null,
                finished ? row.failedCount() : null);
    }
}
