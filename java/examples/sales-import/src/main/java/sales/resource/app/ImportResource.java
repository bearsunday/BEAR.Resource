package sales.resource.app;

import static bear.resource.Method.DELETE;

import bear.resource.JsonSchema;
import bear.resource.Link;
import bear.resource.Resource;
import bear.resource.ResourceUri;
import java.time.Instant;
import java.util.List;
import org.jspecify.annotations.Nullable;
import sales.domain.ImportLine;
import sales.domain.ImportLineQuery;
import sales.domain.ImportOutcome;
import sales.domain.ImportQuery;
import sales.domain.ImportStatus;
import sales.domain.SalesImport;

@ResourceUri("app://self/import")
class ImportResource {
    record ImportBody(
            String importId,
            String fileName,
            Instant uploadedAt,
            ImportStatus importStatus,
            @Nullable Integer importedCount,
            @Nullable Integer duplicateCount,
            @Nullable Integer failedCount,
            List<FailedRow> failedRows) {
        static ImportBody of(SalesImport item, ImportOutcome outcome) {
            return new ImportBody(
                    item.importId(),
                    item.fileName(),
                    item.uploadedAt(),
                    item.importStatus(),
                    item.importedCount(),
                    item.duplicateCount(),
                    item.failedCount(),
                    outcome.failed().stream().map(FailedRow::of).toList());
        }
    }

    record FailedRow(int rowNumber, @Nullable String rowText, @Nullable String failReason) {
        static FailedRow of(ImportLine line) {
            return new FailedRow(line.rowNumber(), line.rowText(), line.failReason());
        }
    }

    private final ImportQuery imports;
    private final ImportLineQuery lines;

    ImportResource(ImportQuery imports, ImportLineQuery lines) {
        this.imports = imports;
        this.lines = lines;
    }

    @Link(rel = "doCancelImport", href = "app://self/import-cancel{?importId}", method = DELETE)
    @Link(rel = "goImportList", href = "app://self/imports")
    @JsonSchema(value = "import.json", params = "import_id.json")
    Resource<ImportBody> onGet(String importId) {
        return imports.item(importId)
                .map(item -> Resource.ok(ImportBody.of(item, new ImportOutcome(lines.list(importId)))))
                .orElseGet(() -> Problems.importNotFound(importId));
    }
}
