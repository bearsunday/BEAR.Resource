package sales.domain;

import bear.mediaquery.DbQuery;
import java.util.List;

public interface ImportLineQuery {
    /** Every row of the import, in file order. */
    @DbQuery("import_line_list")
    List<ImportLine> list(String importId);
}
