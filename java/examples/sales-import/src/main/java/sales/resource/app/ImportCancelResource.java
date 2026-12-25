package sales.resource.app;

import bear.resource.JsonSchema;
import bear.resource.Resource;
import bear.resource.ResourceUri;
import org.springframework.transaction.annotation.Transactional;
import sales.domain.ImportCommand;
import sales.domain.ImportFileCommand;
import sales.domain.ImportLineCommand;
import sales.domain.ImportQuery;
import sales.domain.SaleCommand;

@ResourceUri("app://self/import-cancel")
class ImportCancelResource {
    private final ImportQuery imports;
    private final ImportCommand command;
    private final SaleCommand sales;
    private final ImportLineCommand lines;
    private final ImportFileCommand files;

    ImportCancelResource(
            ImportQuery imports, ImportCommand command, SaleCommand sales, ImportLineCommand lines, ImportFileCommand files) {
        this.imports = imports;
        this.command = command;
        this.sales = sales;
        this.lines = lines;
        this.files = files;
    }

    /** Cancelling an import that is gone gives the same result as cancelling it once. */
    @Transactional
    @JsonSchema(params = "import_id.json")
    Resource<Void> onDelete(String importId) {
        if (command.cancel(importId) == 0) {
            return imports.item(importId)
                    .<Resource<Void>>map(Problems::importNotFinished)
                    .orElseGet(() -> Resource.seeOther("/imports"));
        }

        sales.deleteByImport(importId);
        lines.deleteByImport(importId);
        files.delete(importId);

        return Resource.seeOther("/imports");
    }
}
