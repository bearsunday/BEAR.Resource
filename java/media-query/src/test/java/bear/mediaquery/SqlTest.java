package bear.mediaquery;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class SqlTest {
    @ParameterizedTest
    @ValueSource(strings = {
            "SELECT ':x;' AS \"a:x;\", `b:x;` FROM t WHERE id = :id",
            "SELECT 'it''s :x;' FROM t WHERE id = :id -- :x; it's",
            "/* :x; it's */ SELECT 1 FROM t WHERE id = :id",
            "# it's :x;\nSELECT 1\n  # it's :x;\n FROM t WHERE id = :id",
            "SELECT a::text, '{}'::jsonb #> '{a}' FROM t WHERE id = :id::int",
            "SELECT 1 FROM t WHERE a LIKE 'x' ESCAPE '\\' AND id = :id",
    })
    void aNameOrAnEndInTextIsNone(String text) {
        var sql = Sql.parse(text);

        assertThat(sql.names()).containsExactly("id");
        assertThat(sql.statements()).singleElement().satisfies(statement -> {
            assertThat(statement.closed()).isTrue();
            assertThat(statement.givesRows()).isTrue();
        });
    }

    @Test
    void aHashWithinALineIsAnOperator() {
        assertThat(Sql.parse("SELECT 5 # :mask").statements().getFirst().text()).isEqualTo("SELECT 5 # :mask");
    }

    @Test
    void aNameIsAnyJavaName() {
        assertThat(Sql.parse("SELECT :会員, :a1").names()).containsExactly("会員", "a1");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "(SELECT 1) UNION (SELECT 2)", "values (1)", "WITH a AS (SELECT 1) SELECT * FROM a",
            "WITH gone AS (DELETE FROM t RETURNING id) SELECT id FROM gone",
            "INSERT INTO t VALUES (1) RETURNING id", "SELECT REPLACE(a, 'b', 'c') FROM t",
    })
    void whatGivesRows(String text) {
        var statement = Sql.parse(text).statements().getFirst();

        assertThat(statement.givesRows()).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "WITH a AS (SELECT 1) INSERT INTO t SELECT * FROM a", "UPDATE t SET a = 'x' -- RETURNING id",
            "WITH a AS (INSERT INTO t VALUES (1) RETURNING id) INSERT INTO u SELECT id FROM a", "delete from t",
    })
    void whatOnlyWrites(String text) {
        var statement = Sql.parse(text).statements().getFirst();

        assertThat(statement.givesRows()).isFalse();
        assertThat(statement.isWrite()).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {"SELECT 'it\\'s'", "SELECT 1 /* a", "SELECT 'a", "/* a /* b */ c */ SELECT 1", "SELECT $$ :a $$", "SELECT $a$ b $a$"})
    void whatIsNotClosed(String text) {
        assertThat(Sql.parse(text).statements()).anyMatch(statement -> !statement.closed());
    }
}
