package sales.domain;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.springframework.core.io.ClassPathResource;
import tools.jackson.databind.json.JsonMapper;

/** The rows of the four tables: the memory and the sample database both start from them. */
final class SampleRows {
    record ImportRow(String importId, String fileName, Instant uploadedAt, ImportStatus importStatus) {
    }

    record FileRow(String importId, String salesFile) {
    }

    record LineRow(String importId, int rowNumber, @Nullable String rowText, @Nullable String failReason) {
    }

    record SaleRow(
            LocalDate saleDate,
            String receiptNumber,
            String receiptLineNumber,
            String productName,
            int quantity,
            int amount,
            String importId,
            int rowNumber) {
    }

    private SampleRows() {
    }

    static List<ImportRow> imports() {
        return load("fake/import.jsonl", ImportRow.class);
    }

    static List<FileRow> files() {
        return load("fake/importFile.jsonl", FileRow.class);
    }

    static List<LineRow> lines() {
        return load("fake/importLine.jsonl", LineRow.class);
    }

    static List<SaleRow> sales() {
        return load("fake/sale.jsonl", SaleRow.class);
    }

    private static <T> List<T> load(String path, Class<T> type) {
        try {
            return new ClassPathResource(path).getContentAsString(StandardCharsets.UTF_8).lines()
                    .map(line -> JsonMapper.shared().readValue(line, type))
                    .toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
