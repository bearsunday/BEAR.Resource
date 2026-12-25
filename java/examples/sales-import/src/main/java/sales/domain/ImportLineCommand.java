package sales.domain;

import bear.mediaquery.DbQuery;
import org.jspecify.annotations.Nullable;

public interface ImportLineCommand {
    /** Without a reason, the row had already been imported. */
    @DbQuery("import_line_add")
    void add(String importId, int rowNumber, @Nullable String rowText, @Nullable String failReason);

    @DbQuery("import_line_delete_by_import")
    void deleteByImport(String importId);
}
