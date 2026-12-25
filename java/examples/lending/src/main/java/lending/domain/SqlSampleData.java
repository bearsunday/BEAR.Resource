package lending.domain;

import java.util.List;
import java.util.Locale;
import org.jspecify.annotations.Nullable;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/** Makes the tables and fills an empty database. For development and the tests. */
@Component
@Profile("!fake")
class SqlSampleData implements SampleData {
    private final JdbcClient jdbc;
    private final SampleRows rows;
    private final TransactionTemplate transaction;

    SqlSampleData(JdbcClient jdbc, SampleRows rows, TransactionTemplate transaction) {
        this.jdbc = jdbc;
        this.rows = rows;
        this.transaction = transaction;
        for (var statement : SampleRows.read("schema.sql").split(";")) {
            if (!statement.isBlank()) {
                jdbc.sql(statement).update();
            }
        }

        if (jdbc.sql("SELECT COUNT(*) FROM users").query(Integer.class).single() == 0) {
            reset();
        }
    }

    @Override
    public final void reset() {
        transaction.executeWithoutResult(status -> fill());
    }

    @Override
    public List<User> people() {
        return rows.users();
    }

    private void fill() {
        for (var table : List.of("loans", "equipments", "users")) {
            jdbc.sql("DELETE FROM " + table).update();
        }

        for (var row : rows.users()) {
            insert("users (id, name, phone, role) VALUES (?, ?, ?, ?)", row.id(), row.name(), row.phone(), lower(row.role()));
        }

        for (var row : rows.equipments()) {
            insert("equipments (id, name, category, note, max_days, trouble) VALUES (?, ?, ?, ?, ?, ?)",
                    row.equipmentId(), row.name(), lower(row.category()), row.note(), row.maxDays(), row.trouble());
        }

        for (var row : rows.loans()) {
            insert("loans (id, equipment_id, borrower_id, start_on, end_on, status, returned_on) VALUES (?, ?, ?, ?, ?, ?, ?)",
                    row.loanId(), row.equipmentId(), row.borrowerId(), row.startOn().toString(), row.endOn().toString(), lower(row.status()),
                    row.returnedOn() == null ? null : row.returnedOn().toString());
        }
    }

    private void insert(String into, @Nullable Object... values) {
        jdbc.sql("INSERT INTO " + into).params(values).update();
    }

    private static String lower(Enum<?> value) {
        return value.name().toLowerCase(Locale.ROOT);
    }
}
