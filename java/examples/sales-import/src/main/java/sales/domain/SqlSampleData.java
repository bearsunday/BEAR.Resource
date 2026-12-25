package sales.domain;

import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/** Fills an empty database, only when sales.sample-data is true. */
@Component
@Profile("!fake")
@ConditionalOnBooleanProperty("sales.sample-data")
class SqlSampleData implements SampleData {
    private final JdbcClient jdbc;
    private final TransactionTemplate transaction;
    private final ImportCommand imports;
    private final ImportFileCommand files;
    private final ImportLineCommand lines;
    private final SaleCommand sales;

    SqlSampleData(
            JdbcClient jdbc,
            TransactionTemplate transaction,
            ImportCommand imports,
            ImportFileCommand files,
            ImportLineCommand lines,
            SaleCommand sales) {
        this.jdbc = jdbc;
        this.transaction = transaction;
        this.imports = imports;
        this.files = files;
        this.lines = lines;
        this.sales = sales;
        if (jdbc.sql("SELECT COUNT(*) FROM imports").query(Integer.class).single() == 0) {
            reset();
        }
    }

    @Override
    public final void reset() {
        transaction.executeWithoutResult(status -> fill());
    }

    private void fill() {
        for (var table : new String[] {"sales", "import_lines", "import_files", "imports"}) {
            jdbc.sql("DELETE FROM " + table).update();
        }

        SampleRows.imports().forEach(row -> {
            imports.add(row.importId(), row.fileName(), row.uploadedAt());
            if (row.importStatus() != ImportStatus.WAITING) {
                imports.start(row.importId());
            }

            if (row.importStatus() == ImportStatus.FINISHED) {
                imports.finish(row.importId());
            }
        });
        SampleRows.files().forEach(row -> files.add(row.importId(), row.salesFile()));
        SampleRows.lines().forEach(row -> lines.add(row.importId(), row.rowNumber(), row.rowText(), row.failReason()));
        SampleRows.sales().forEach(row -> sales.add(
                row.saleDate(), row.receiptNumber(), row.receiptLineNumber(), row.productName(),
                row.quantity(), row.amount(), row.importId(), row.rowNumber()));
    }
}
