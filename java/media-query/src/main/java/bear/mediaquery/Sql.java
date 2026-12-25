package bear.mediaquery;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/** The statements of one SQL file and the names of the parameters they take. */
record Sql(List<String> statements, Set<String> names) {
    /** Text and comments come first, so that a {@code ;} or a {@code :name} in them is not taken for one. */
    private static final Pattern TOKEN = Pattern.compile(
            "'(?:[^']|'')*'|\"[^\"]*\"|`[^`]*`|--[^\\n]*|/\\*.*?\\*/|::|:(?<name>[A-Za-z_]\\w*)|(?<end>;)", Pattern.DOTALL);
    private static final Pattern COMMENT = Pattern.compile("--[^\\n]*|/\\*.*?\\*/", Pattern.DOTALL);

    static Sql parse(String text) {
        var statements = new ArrayList<String>();
        var names = new LinkedHashSet<String>();
        var token = TOKEN.matcher(text);
        var start = 0;
        while (token.find()) {
            if (token.group("name") != null) {
                names.add(token.group("name"));
            } else if (token.group("end") != null) {
                add(statements, text.substring(start, token.start()));
                start = token.end();
            }
        }

        add(statements, text.substring(start));

        return new Sql(List.copyOf(statements), names);
    }

    /** Whether it reads a value rather than affects rows. */
    boolean isSelect() {
        return COMMENT.matcher(statements.getLast()).replaceAll("").strip().toUpperCase(Locale.ROOT).startsWith("SELECT");
    }

    private static void add(List<String> statements, String statement) {
        if (!COMMENT.matcher(statement).replaceAll("").isBlank()) {
            statements.add(statement.strip());
        }
    }
}
