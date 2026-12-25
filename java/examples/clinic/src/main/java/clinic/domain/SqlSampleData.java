package clinic.domain;

import java.util.Locale;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/** Fills an empty database, only when clinic.sample-data is true. */
@Component
@Profile("!fake")
@ConditionalOnBooleanProperty("clinic.sample-data")
class SqlSampleData implements SampleData {
    private final JdbcClient jdbc;
    private final FakeData data;
    private final TransactionTemplate transaction;

    /** @param migrated the tables have to be there */
    SqlSampleData(Migrations migrated, JdbcClient jdbc, FakeData data, TransactionTemplate transaction) {
        this.jdbc = jdbc;
        this.data = data;
        this.transaction = transaction;
        if (isEmpty("bookings")) {
            reset();
        } else if (isEmpty("users")) {
            // A database from before the sign-in: its bookings stay, and somebody has to be able to sign in
            transaction.executeWithoutResult(status -> addUsers());
        }
    }

    @Override
    public final void reset() {
        transaction.executeWithoutResult(status -> {
            jdbc.sql("DELETE FROM bookings").update();
            jdbc.sql("DELETE FROM users").update();
            addUsers();
            for (var row : data.bookings()) {
                var booking = row.booking();
                jdbc.sql("INSERT INTO bookings (id, patient_id, doctor_id, date, time, patient_name, phone, symptoms, medicine, status) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)")
                        .params(booking.bookingId(), row.patientId(), booking.doctorId(), booking.date().toString(), booking.time(), booking.patientName(),
                                booking.phone(), booking.symptoms(), booking.medicine(), booking.status().name().toLowerCase(Locale.ROOT))
                        .update();
            }
        });
    }

    private void addUsers() {
        for (var user : data.users()) {
            jdbc.sql("INSERT INTO users (id, name, phone, role) VALUES (?, ?, ?, ?)")
                    .params(user.id(), user.name(), user.phone(), user.role().name().toLowerCase(Locale.ROOT))
                    .update();
        }
    }

    private boolean isEmpty(String table) {
        return jdbc.sql("SELECT COUNT(*) FROM " + table).query(Integer.class).single() == 0;
    }
}
