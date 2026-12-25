package bear.mediaquery;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/** The statements of one SQL file. */
record Sql(List<Statement> statements) {
    /**
     * Text and comments come first, so that a {@code ;} or a {@code :name} in them is not taken for one. What is left of
     * a quote or a comment is {@code open}: {@code \'}, {@code $$} and a comment in a comment depend on the database.
     */
    private static final Pattern TOKEN = Pattern.compile(
            "'[^']*+'|\"[^\"]*+\"|`[^`]*+`|--[^\\n]*|/\\*.*?\\*/|(?<hash>^\\h*#(?![>-])[^\\n]*)"
                    + "|(?<open>['\"`]|/\\*|\\*/|(?<![\\w$])\\$\\w*\\$)"
                    + "|::|:(?<name>[\\p{L}_$][\\w$]*)|(?<end>;)|(?<paren>[()])|(?<![\\w$.])(?<word>[\\p{L}_][\\w$]*)",
            Pattern.DOTALL | Pattern.MULTILINE | Pattern.UNICODE_CHARACTER_CLASS);

    private static final Set<String> ROWS = Set.of("SELECT", "VALUES", "TABLE");
    private static final Set<String> WRITES = Set.of("INSERT", "UPDATE", "DELETE", "MERGE", "REPLACE");

    /**
     * @param names the parameters it takes
     * @param first its first word
     * @param words the words outside of parentheses, in upper case
     * @param closed whether every quote and comment ends
     */
    record Statement(String text, Set<String> names, String first, List<String> words, boolean closed) {
        /** Whether there are rows to read. */
        boolean givesRows() {
            return ROWS.contains(verb()) || WRITES.contains(verb()) && words.contains("RETURNING");
        }

        /** Whether it only affects rows. A statement like CALL is neither known to do so nor to give rows. */
        boolean isWrite() {
            return WRITES.contains(verb()) && !givesRows();
        }

        private String verb() {
            return first.equals("WITH")
                    ? words.stream().filter(word -> ROWS.contains(word) || WRITES.contains(word)).findFirst().orElse("SELECT")
                    : first;
        }
    }

    static Sql parse(String text) {
        var statements = new ArrayList<Statement>();
        var token = TOKEN.matcher(text);
        var part = new Part();
        var start = 0;
        while (token.find()) {
            // A # comment goes, because Spring does not know it when it looks for the names. Elsewhere in a line # is an operator
            if (token.group("hash") != null || token.group("end") != null) {
                part.text.append(text, start, token.start());
                start = token.end();
            }

            if (token.group("end") != null) {
                part.addTo(statements);
                part = new Part();
            } else if (token.group("name") != null) {
                part.names.add(token.group("name"));
            } else if (token.group("open") != null) {
                part.closed = false;
            } else if (token.group("paren") != null) {
                part.depth += token.group("paren").equals("(") ? 1 : -1;
            } else if (token.group("word") != null) {
                part.word(token.group("word").toUpperCase(Locale.ROOT));
            }
        }

        part.text.append(text.substring(start));
        part.addTo(statements);

        return new Sql(List.copyOf(statements));
    }

    /** The parameters of all statements. */
    Set<String> names() {
        var names = new LinkedHashSet<String>();
        statements.forEach(statement -> names.addAll(statement.names()));

        return names;
    }

    /** A statement as far as it is read. */
    private static final class Part {
        private final StringBuilder text = new StringBuilder();
        private final Set<String> names = new LinkedHashSet<>();
        private final List<String> words = new ArrayList<>();
        private String first = "";
        private int depth;
        private boolean closed = true;

        void word(String word) {
            if (first.isEmpty()) {
                first = word;
            }

            if (depth == 0) {
                words.add(word);
            }
        }

        /** Unless it is only comments. */
        void addTo(List<Statement> statements) {
            if (!first.isEmpty() || !closed) {
                statements.add(new Statement(text.toString().strip(), names, first, words, closed));
            }
        }
    }
}
