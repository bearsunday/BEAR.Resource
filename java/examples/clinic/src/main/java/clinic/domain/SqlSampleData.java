package clinic.domain;

import java.util.Locale;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/** Fills an empty database. */
@Component
@Profile("!fake")
class SqlSampleData implements SampleData {
    private final JdbcClient jdbc;
    private final FakeData data;
    private final TransactionTemplate transaction;

    /** @param migrated the tables have to be there */
    SqlSampleData(Migrations migrated, JdbcClient jdbc, FakeData data, TransactionTemplate transaction) {
        this.jdbc = jdbc;
        this.data = data;
        this.transaction = transaction;
        if (jdbc.sql("SELECT COUNT(*) FROM bookings").query(Integer.class).single() == 0) {
            reset();
        }
    }

    @Override
    public final void reset() {
        transaction.executeWithoutResult(status -> {
            jdbc.sql("DELETE FROM bookings").update();
            for (var booking : data.bookings()) {
                jdbc.sql("INSERT INTO bookings (id, doctor_id, date, time, patient_name, phone, symptoms, medicine, status) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)")
                        .params(booking.bookingId(), booking.doctorId(), booking.date().toString(), booking.time(), booking.patientName(),
                                booking.phone(), booking.symptoms(), booking.medicine(), booking.status().name().toLowerCase(Locale.ROOT))
                        .update();
            }
        });
    }
}
