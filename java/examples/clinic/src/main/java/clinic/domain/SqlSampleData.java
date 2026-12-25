package clinic.domain;

import java.util.Locale;
import javax.sql.DataSource;
import org.springframework.context.annotation.Profile;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/** Makes the tables and fills an empty database. */
@Component
@Profile("!fake")
class SqlSampleData implements SampleData {
    private final JdbcClient jdbc;
    private final FakeData data;
    private final TransactionTemplate transaction;

    SqlSampleData(DataSource dataSource, JdbcClient jdbc, FakeData data, TransactionTemplate transaction) {
        this.jdbc = jdbc;
        this.data = data;
        this.transaction = transaction;
        new ResourceDatabasePopulator(new ClassPathResource("schema.sql")).execute(dataSource);
        if (jdbc.sql("SELECT COUNT(*) FROM bookings").query(Integer.class).single() == 0) {
            reset();
        }
    }

    @Override
    public final void reset() {
        transaction.executeWithoutResult(status -> {
            jdbc.sql("DELETE FROM bookings").update();
            for (var booking : data.bookings()) {
                jdbc.sql("INSERT INTO bookings (id, date, time, patient_name, phone, status) VALUES (?, ?, ?, ?, ?, ?)")
                        .params(booking.bookingId(), booking.date().toString(), booking.time(), booking.patientName(), booking.phone(),
                                booking.status().name().toLowerCase(Locale.ROOT))
                        .update();
            }
        });
    }
}
