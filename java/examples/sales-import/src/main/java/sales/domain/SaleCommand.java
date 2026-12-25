package sales.domain;

import bear.mediaquery.DbQuery;
import java.time.LocalDate;

public interface SaleCommand {
    /** Changes nothing, and returns 0, when a sale has the same date, receipt number and line number. */
    @DbQuery("sale_add")
    int add(
            LocalDate saleDate,
            String receiptNumber,
            String receiptLineNumber,
            String productName,
            int quantity,
            int amount,
            String importId,
            int rowNumber);

    @DbQuery("sale_delete_by_import")
    void deleteByImport(String importId);
}
