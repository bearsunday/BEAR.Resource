package sales.domain;

import bear.mediaquery.DbQuery;
import java.util.Optional;

public interface ImportFileQuery {
    @DbQuery("import_file_item")
    Optional<ImportFile> item(String importId);
}
