package sales.batch;

import java.util.HashSet;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import sales.domain.ImportCommand;
import sales.domain.ImportFileQuery;
import sales.domain.ImportLineCommand;
import sales.domain.JapanTime;
import sales.domain.SaleCommand;
import sales.domain.SaleLine;
import sales.domain.SalesCsv;

/** Puts the rows of one running import into the sales, all of them or none. */
@Component
class SalesImporter {
    private final ImportFileQuery files;
    private final ImportCommand imports;
    private final ImportLineCommand lines;
    private final SaleCommand sales;
    private final JapanTime time;

    SalesImporter(ImportFileQuery files, ImportCommand imports, ImportLineCommand lines, SaleCommand sales, JapanTime time) {
        this.files = files;
        this.imports = imports;
        this.lines = lines;
        this.sales = sales;
        this.time = time;
    }

    @Transactional
    public void importRows(String importId) {
        var file = files.item(importId).orElseThrow(() -> new IllegalStateException("No file for the import " + importId));
        var today = time.today();
        var seen = new HashSet<SaleLine.Key>();
        for (var row : SalesCsv.rows(file.body())) {
            try {
                var line = SaleLine.parse(row.text(), today);
                if (!seen.add(line.key())) {
                    lines.add(importId, row.rowNumber(), row.text(), "同じファイルの中で、同じ明細が 2 回目に出ました。");
                } else if (add(importId, row.rowNumber(), line) == 0) {
                    lines.add(importId, row.rowNumber(), null, null);
                }
            } catch (SaleLine.Unreadable e) {
                lines.add(importId, row.rowNumber(), row.text(), e.getMessage());
            }
        }

        // Another run finished it in the meantime: what this one wrote must go.
        if (imports.finish(importId) == 0) {
            throw new IllegalStateException("The import is not running: " + importId);
        }
    }

    private int add(String importId, int rowNumber, SaleLine line) {
        return sales.add(
                line.key().saleDate(),
                line.key().receiptNumber(),
                line.key().receiptLineNumber(),
                line.productName(),
                line.quantity(),
                line.amount(),
                importId,
                rowNumber);
    }
}
