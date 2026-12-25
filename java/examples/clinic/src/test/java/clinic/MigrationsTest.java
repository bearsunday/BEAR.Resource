package clinic;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;

/** The application starts with the database of the first version, and its bookings stay. */
class MigrationsTest {
    @Test
    void theBookingsOfTheFirstVersionStay() throws Exception {
        var file = Path.of("target/migration.sqlite3");
        Files.deleteIfExists(file);
        var url = "jdbc:sqlite:" + file + "?foreign_keys=on&transaction_mode=IMMEDIATE";
        var before = new DriverManagerDataSource(url);
        new ResourceDatabasePopulator(new ClassPathResource("schema/1.sql")).execute(before);
        JdbcClient.create(before).sql("INSERT INTO bookings (id, date, time, patient_name, phone) VALUES ('old', '2026-01-16', '09:00', '前からの人', '090-0000-0000')")
                .update();

        for (var start = 0; start < 2; start++) {
            try (var app = new SpringApplicationBuilder(ClinicApplication.class).run("--server.port=0", "--spring.datasource.url=" + url)) {
                assertThat(app.getBean(clinic.domain.BookingQuery.class).item("old")).hasValueSatisfying(booking -> {
                    assertThat(booking.doctorName()).isEqualTo("桜井先生");
                    assertThat(booking.patientName()).isEqualTo("前からの人");
                });
                assertThat(app.getBean(clinic.domain.UserQuery.class).list()).isNotEmpty();
            }
        }
    }
}
