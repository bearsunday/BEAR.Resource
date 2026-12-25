package sales.domain;

import bear.mediaquery.DbQuery;
import bear.mediaquery.Pager;
import bear.mediaquery.Pages;
import java.util.List;
import java.util.Optional;

public interface ImportQuery {
    @DbQuery(value = "import_item", factory = SalesImportFactory.class)
    Optional<SalesImport> item(String importId);

    /** The latest upload first. */
    @DbQuery(value = "import_list", factory = SalesImportFactory.class)
    @Pager(20)
    Pages<SalesImport> list();

    /** The ids of the imports that are not finished, in the order they were uploaded. */
    @DbQuery("import_list_pending")
    List<String> pending();
}
