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
            "'[^']*+(?:''[^']*+)*+'|\"[^\"]*\"|`[^`]*`|--[^\\n]*|/\\*.*?\\*/|::|:(?<name>[A-Za-z_]\\w*)|(?<end>;)", Pattern.DOTALL);
    private static final Pattern COMMENT = Pattern.compile("--[^\\n]*|/\\*.*?\\*/", Pattern.DOTALL);

    private static final Pattern TEXT = Pattern.compile("'[^']*+(?:''[^']*+)*+'");
    private static final Pattern WRITE = Pattern.compile("\\b(?:INSERT|UPDATE|DELETE|REPLACE|MERGE)\\b");
    private static final Pattern RETURNING = Pattern.compile("\\bRETURNING\\b", Pattern.CASE_INSENSITIVE);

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
        var last = TEXT.matcher(COMMENT.matcher(statements.getLast()).replaceAll("")).replaceAll("''").strip().toUpperCase(Locale.ROOT);

        return last.startsWith("SELECT") || last.startsWith("WITH") && !WRITE.matcher(last).find();
    }

    /** Whether it writes and gives the rows it wrote. */
    boolean isReturning() {
        return RETURNING.matcher(COMMENT.matcher(statements.getLast()).replaceAll("")).find();
    }

    private static void add(List<String> statements, String statement) {
        if (!COMMENT.matcher(statement).replaceAll("").isBlank()) {
            statements.add(statement.strip());
        }
    }
}
