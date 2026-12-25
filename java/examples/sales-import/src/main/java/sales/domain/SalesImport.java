package sales.domain;

import java.time.Instant;
import org.jspecify.annotations.Nullable;

/** One upload. The counts are null until it is finished. */
public record SalesImport(
        String importId,
        String fileName,
        Instant uploadedAt,
        ImportStatus importStatus,
        @Nullable Integer importedCount,
        @Nullable Integer duplicateCount,
        @Nullable Integer failedCount) {
}
