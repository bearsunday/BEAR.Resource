package approval;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.jdbc.core.simple.JdbcClient;

/** What nobody has asked to fill with the sample data, such as the database of production, has the tables and no rows. */
class EmptyDatabaseTest {
    @Test
    void itStaysEmpty() throws Exception {
        var file = Path.of("target/empty.sqlite3");
        Files.deleteIfExists(file);

        for (var start = 0; start < 2; start++) {
            try (var app = new SpringApplicationBuilder(ApprovalApplication.class)
                    .run("--server.port=0", "--approval.sample-data=false", "--spring.datasource.url=jdbc:sqlite:" + file)) {
                var rows = app.getBean(JdbcClient.class).sql("SELECT COUNT(*) FROM users").query(Integer.class).single();
                assertThat(rows).isZero();
            }
        }
    }
}
