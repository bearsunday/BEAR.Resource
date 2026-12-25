package sales.domain;

import static java.util.Comparator.comparing;
import static java.util.Comparator.comparingInt;
import static java.util.Comparator.comparingLong;
import static java.util.Comparator.reverseOrder;
import static java.util.stream.Collectors.groupingBy;
import static java.util.stream.Collectors.summingLong;

import bear.mediaquery.Pages;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import sales.domain.ImportLine.Outcome;
import sales.domain.SampleRows.ImportRow;
import sales.domain.SampleRows.LineRow;
import sales.domain.SampleRows.SaleRow;

/**
 * The four tables in memory: what the SQL does, one statement at a time, but nothing is rolled back.
 *
 * <p>One class for each pair of a query and a command, because their methods have the same names.
 */
@Component
@Profile("fake")
class FakeDb implements SampleData {
    private record SaleKey(LocalDate saleDate, String receiptNumber, String receiptLineNumber) {
    }

    private final Map<String, ImportRow> imports = new LinkedHashMap<>();
    private final Map<String, String> files = new LinkedHashMap<>();
    private final List<LineRow> lines = new ArrayList<>();
    private final Map<SaleKey, SaleRow> sales = new LinkedHashMap<>();

    FakeDb() {
        reset();
    }

    @Override
    public final synchronized void reset() {
        imports.clear();
        files.clear();
        lines.clear();
        sales.clear();
        SampleRows.imports().forEach(row -> imports.put(row.importId(), row));
        SampleRows.files().forEach(row -> files.put(row.importId(), row.salesFile()));
        lines.addAll(SampleRows.lines());
        SampleRows.sales().forEach(this::insert);
    }

    /** ON CONFLICT DO NOTHING. */
    private int insert(SaleRow row) {
        return sales.putIfAbsent(new SaleKey(row.saleDate(), row.receiptNumber(), row.receiptLineNumber()), row) == null ? 1 : 0;
    }

    private int move(String importId, ImportStatus to, ImportStatus... from) {
        var row = imports.get(importId);
        if (row == null || !List.of(from).contains(row.importStatus())) {
            return 0;
        }

        imports.put(importId, new ImportRow(importId, row.fileName(), row.uploadedAt(), to));

        return 1;
    }

    private SalesImport entity(ImportRow row) {
        if (row.importStatus() != ImportStatus.FINISHED) {
            return new SalesImport(row.importId(), row.fileName(), row.uploadedAt(), row.importStatus(), null, null, null);
        }

        var ofImport = lines.stream().filter(line -> line.importId().equals(row.importId())).toList();
        var failed = (int) ofImport.stream().filter(line -> line.failReason() != null).count();
        var imported = (int) sales.values().stream().filter(sale -> sale.importId().equals(row.importId())).count();

        return new SalesImport(
                row.importId(), row.fileName(), row.uploadedAt(), row.importStatus(), imported, ofImport.size() - failed, failed);
    }

    @Component
    @Profile("fake")
    static class Imports implements ImportQuery, ImportCommand {
        private final FakeDb db;

        Imports(FakeDb db) {
            this.db = db;
        }

        @Override
        public Optional<SalesImport> item(String importId) {
            synchronized (db) {
                return Optional.ofNullable(db.imports.get(importId)).map(db::entity);
            }
        }

        @Override
        public Pages<SalesImport> list() {
            synchronized (db) {
                return Pages.of(db.imports.values().stream()
                        .sorted(comparing(ImportRow::uploadedAt).thenComparing(ImportRow::importId).reversed())
                        .map(db::entity)
                        .toList(), 20);
            }
        }

        @Override
        public List<String> pending() {
            synchronized (db) {
                return db.imports.values().stream()
                        .filter(row -> row.importStatus() != ImportStatus.FINISHED)
                        .sorted(comparing(ImportRow::uploadedAt).thenComparing(ImportRow::importId))
                        .map(ImportRow::importId)
                        .toList();
            }
        }

        @Override
        public void add(String importId, String fileName, Instant uploadedAt) {
            synchronized (db) {
                // The column holds no fraction of a second.
                var row = new ImportRow(importId, fileName, uploadedAt.truncatedTo(ChronoUnit.SECONDS), ImportStatus.WAITING);
                db.imports.put(importId, row);
            }
        }

        @Override
        public int start(String importId) {
            synchronized (db) {
                return db.move(importId, ImportStatus.RUNNING, ImportStatus.WAITING, ImportStatus.RUNNING);
            }
        }

        @Override
        public int finish(String importId) {
            synchronized (db) {
                return db.move(importId, ImportStatus.FINISHED, ImportStatus.RUNNING);
            }
        }

        @Override
        public int cancel(String importId) {
            synchronized (db) {
                return db.imports.values().removeIf(row ->
                        row.importId().equals(importId) && row.importStatus() == ImportStatus.FINISHED) ? 1 : 0;
            }
        }
    }

    @Component
    @Profile("fake")
    static class Files implements ImportFileQuery, ImportFileCommand {
        private final FakeDb db;

        Files(FakeDb db) {
            this.db = db;
        }

        @Override
        public Optional<ImportFile> item(String importId) {
            synchronized (db) {
                return Optional.ofNullable(db.files.get(importId)).map(body -> new ImportFile(importId, body));
            }
        }

        @Override
        public void add(String importId, String salesFile) {
            synchronized (db) {
                db.files.put(importId, salesFile);
            }
        }

        @Override
        public void delete(String importId) {
            synchronized (db) {
                db.files.remove(importId);
            }
        }

        @Override
        public void purgeFinished() {
            synchronized (db) {
                db.imports.values().stream()
                        .filter(row -> row.importStatus() == ImportStatus.FINISHED)
                        .forEach(row -> db.files.remove(row.importId()));
            }
        }
    }

    @Component
    @Profile("fake")
    static class Lines implements ImportLineQuery, ImportLineCommand {
        private final FakeDb db;

        Lines(FakeDb db) {
            this.db = db;
        }

        @Override
        public List<ImportLine> list(String importId) {
            synchronized (db) {
                var imported = db.sales.values().stream()
                        .filter(row -> row.importId().equals(importId))
                        .map(row -> new ImportLine(row.rowNumber(), Outcome.IMPORTED, null, null));
                var others = db.lines.stream()
                        .filter(row -> row.importId().equals(importId))
                        .map(row -> new ImportLine(
                                row.rowNumber(),
                                row.failReason() == null ? Outcome.DUPLICATE : Outcome.FAILED,
                                row.rowText(),
                                row.failReason()));

                return Stream.concat(imported, others).sorted(comparingInt(ImportLine::rowNumber)).toList();
            }
        }

        @Override
        public void add(String importId, int rowNumber, @Nullable String rowText, @Nullable String failReason) {
            synchronized (db) {
                db.lines.add(new LineRow(importId, rowNumber, rowText, failReason));
            }
        }

        @Override
        public void deleteByImport(String importId) {
            synchronized (db) {
                db.lines.removeIf(row -> row.importId().equals(importId));
            }
        }
    }

    @Component
    @Profile("fake")
    static class Sales implements SaleCommand, MonthQuery {
        private final FakeDb db;

        Sales(FakeDb db) {
            this.db = db;
        }

        @Override
        public int add(
                LocalDate saleDate,
                String receiptNumber,
                String receiptLineNumber,
                String productName,
                int quantity,
                int amount,
                String importId,
                int rowNumber) {
            synchronized (db) {
                return db.insert(new SaleRow(
                        saleDate, receiptNumber, receiptLineNumber, productName, quantity, amount, importId, rowNumber));
            }
        }

        @Override
        public void deleteByImport(String importId) {
            synchronized (db) {
                db.sales.values().removeIf(row -> row.importId().equals(importId));
            }
        }

        @Override
        public Pages<MonthTotal> list() {
            synchronized (db) {
                var totals = db.sales.values().stream()
                        .collect(groupingBy(Sales::month, () -> new TreeMap<>(reverseOrder()), summingLong(SaleRow::amount)));

                return Pages.of(totals.entrySet().stream().map(row -> new MonthTotal(row.getKey(), row.getValue())).toList(), 20);
            }
        }

        @Override
        public List<ProductSales> item(String month) {
            synchronized (db) {
                return db.sales.values().stream()
                        .filter(row -> month(row).equals(month))
                        .collect(groupingBy(SaleRow::productName))
                        .entrySet().stream()
                        .map(product -> new ProductSales(
                                product.getKey(),
                                product.getValue().stream().mapToLong(SaleRow::quantity).sum(),
                                product.getValue().stream().mapToLong(SaleRow::amount).sum()))
                        .sorted(comparingLong(ProductSales::amount).reversed().thenComparing(ProductSales::productName))
                        .toList();
            }
        }

        private static String month(SaleRow row) {
            return row.saleDate().toString().substring(0, 7);
        }
    }
}
