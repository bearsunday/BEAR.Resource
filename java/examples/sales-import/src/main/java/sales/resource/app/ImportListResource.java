package sales.resource.app;

import static bear.resource.Method.POST;

import bear.resource.Default;
import bear.resource.JsonSchema;
import bear.resource.Link;
import bear.resource.Resource;
import bear.resource.ResourceUri;
import bear.resource.UploadedFile;
import java.time.Clock;
import java.util.List;
import java.util.Locale;
import org.jspecify.annotations.Nullable;
import org.springframework.transaction.annotation.Transactional;
import sales.domain.IdGenerator;
import sales.domain.ImportCommand;
import sales.domain.ImportFileCommand;
import sales.domain.ImportQuery;
import sales.domain.SalesCsv;
import sales.domain.SalesImport;
import sales.domain.UploadRefusal;

@ResourceUri("app://self/imports")
class ImportListResource {
    private static final int MAX_FILE_NAME = 255;

    record ImportListBody(int page, int lastPage, List<SalesImport> imports) {
    }

    record ImportRef(String importId) {
    }

    private final ImportQuery imports;
    private final ImportCommand command;
    private final ImportFileCommand files;
    private final IdGenerator ids;
    private final Clock clock;

    ImportListResource(ImportQuery imports, ImportCommand command, ImportFileCommand files, IdGenerator ids, Clock clock) {
        this.imports = imports;
        this.command = command;
        this.files = files;
        this.ids = ids;
        this.clock = clock;
    }

    @Link(rel = "goImport", href = "app://self/import{?importId}")
    @Link(rel = "doUploadSales", href = "app://self/imports", method = POST)
    @Link(rel = "goImportList", href = "app://self/imports")
    @Link(rel = "goMonthList", href = "app://self/months")
    @JsonSchema("importList.json")
    Resource<ImportListBody> onGet(@Default("1") int page) {
        var found = imports.list().page(page);

        return Resource.ok(new ImportListBody(found.number(), found.last(), found.items()));
    }

    /** Keeps the file with the import; the rows are imported later. */
    @Transactional
    @JsonSchema("importRef.json")
    Resource<ImportRef> onPost(@Nullable UploadedFile salesFile) {
        if (salesFile == null) {
            return Problems.fileRefused(UploadRefusal.NO_FILE);
        }

        if (!salesFile.fileName().toLowerCase(Locale.ROOT).endsWith(".csv")) {
            return Problems.fileRefused(UploadRefusal.NOT_CSV);
        }

        if (salesFile.content().length > SalesCsv.MAX_BYTES) {
            return Problems.fileRefused(UploadRefusal.TOO_LARGE);
        }

        var text = SalesCsv.decode(salesFile.content());
        if (text.isEmpty()) {
            return Problems.fileRefused(UploadRefusal.NOT_CSV);
        }

        var refusal = SalesCsv.refusal(text.get());
        if (refusal != null) {
            return Problems.fileRefused(refusal);
        }

        var importId = ids.next();
        command.add(importId, nameOf(salesFile), clock.instant());
        files.add(importId, text.get());

        return Resource.created("/import?importId=" + importId, new ImportRef(importId));
    }

    /** Some browsers send the path too. A name that is too long keeps its end, with the date and the extension. */
    private static String nameOf(UploadedFile file) {
        var name = file.fileName().replaceFirst("^.*[/\\\\]", "").replaceAll("\\p{Cntrl}", "");
        var length = name.codePointCount(0, name.length());

        return length <= MAX_FILE_NAME ? name : name.substring(name.offsetByCodePoints(0, length - MAX_FILE_NAME));
    }
}
