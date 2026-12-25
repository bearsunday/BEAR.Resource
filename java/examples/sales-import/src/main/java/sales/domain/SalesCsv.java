package sales.domain;

import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

/** The text of a sales CSV: the header on line 1, then one sale on each line. */
public final class SalesCsv {
    public static final int MAX_BYTES = 2 * 1024 * 1024;
    public static final int MAX_ROWS = 10_000;
    static final List<String> HEADER = List.of("売上日", "レシート番号", "明細番号", "商品名", "数量", "金額");

    /** A line that is not blank, with its number in the file. */
    public record Line(int rowNumber, String text) {
    }

    private SalesCsv() {
    }

    /** UTF-8 with or without a BOM, or else what Excel saves as Shift_JIS; empty when it is neither. */
    public static Optional<String> decode(byte[] content) {
        return decode(content, StandardCharsets.UTF_8)
                .map(text -> text.startsWith("\uFEFF") ? text.substring(1) : text)
                .or(() -> decode(content, Charset.forName("windows-31j")));
    }

    private static Optional<String> decode(byte[] content, Charset charset) {
        try {
            return Optional.of(charset.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(content))
                    .toString());
        } catch (CharacterCodingException e) {
            return Optional.empty();
        }
    }

    /** Why the text is not accepted; null when it is. */
    public static @Nullable UploadRefusal refusal(String text) {
        if (text.isBlank()) {
            return UploadRefusal.EMPTY;
        }

        if (!fields(lines(text)[0]).stream().map(String::strip).toList().equals(HEADER)) {
            return UploadRefusal.BAD_HEADER;
        }

        return rows(text).size() > MAX_ROWS ? UploadRefusal.TOO_LARGE : null;
    }

    /** The lines after the header. */
    public static List<Line> rows(String text) {
        var lines = lines(text);
        var rows = new ArrayList<Line>();
        for (var i = 1; i < lines.length; i++) {
            if (!lines[i].isBlank()) {
                rows.add(new Line(i + 1, lines[i]));
            }
        }

        return rows;
    }

    private static String[] lines(String text) {
        return text.split("\r?\n", -1);
    }

    /** The fields of one line. A quote that is not closed runs to the end of the line. */
    static List<String> fields(String line) {
        var fields = new ArrayList<String>();
        var field = new StringBuilder();
        var quoted = false;
        for (var i = 0; i < line.length(); i++) {
            var c = line.charAt(i);
            if (quoted && c == '"' && i + 1 < line.length() && line.charAt(i + 1) == '"') {
                field.append(c);
                i++;
            } else if (c == '"' && (quoted || field.isEmpty())) {
                quoted = !quoted;
            } else if (c == ',' && !quoted) {
                fields.add(field.toString());
                field.setLength(0);
            } else {
                field.append(c);
            }
        }

        fields.add(field.toString());

        return fields;
    }
}
