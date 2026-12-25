package sales.batch;

import org.springframework.stereotype.Component;
import sales.domain.ImportLineQuery;
import sales.domain.ImportOutcome;
import sales.domain.ImportQuery;

/** Writes the notice of a finished import and hands it to the mailer. */
@Component
class ImportNotice {
    private static final String SUBJECT = "売上の取り込みが終わりました";
    private static final int ROWS_SHOWN = 10;

    private final ImportQuery imports;
    private final ImportLineQuery lines;
    private final NoticeMailer mailer;
    private final SalesProperties properties;

    ImportNotice(ImportQuery imports, ImportLineQuery lines, NoticeMailer mailer, SalesProperties properties) {
        this.imports = imports;
        this.lines = lines;
        this.mailer = mailer;
        this.properties = properties;
    }

    void send(String importId) {
        var item = imports.item(importId);
        if (item.isEmpty()) {
            return; // cancelled already
        }

        var outcome = new ImportOutcome(lines.list(importId));
        var failed = outcome.failed();
        var body = new StringBuilder("""
                ファイル名: %s
                取り込んだ行: %d 行
                取り込み済みだった行: %d 行
                取り込めなかった行: %d 行

                結果の画面: %s/import?importId=%s
                """.formatted(
                item.get().fileName(), outcome.importedCount(), outcome.duplicateCount(), failed.size(), properties.appUrl(), importId));
        if (!failed.isEmpty()) {
            body.append("\n取り込めなかった行").append(failed.size() > ROWS_SHOWN ? "（最初の 10 行）" : "").append(":\n");
            failed.stream().limit(ROWS_SHOWN).forEach(line ->
                    body.append("%d 行目: %s\n  %s\n".formatted(line.rowNumber(), line.failReason(), line.rowText())));
        }

        mailer.send(failed.isEmpty() ? SUBJECT : "【取り込めなかった行があります】" + SUBJECT, body.toString());
    }
}
