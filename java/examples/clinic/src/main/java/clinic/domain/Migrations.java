package clinic.domain;

import java.nio.charset.StandardCharsets;
import javax.sql.DataSource;
import org.springframework.context.annotation.Profile;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/** Brings a database of any earlier version to this one: schema/1.sql, 2.sql and so on, each once. */
@Component
@Profile("!fake")
class Migrations {
    Migrations(DataSource dataSource, JdbcClient jdbc, TransactionTemplate transaction) {
        transaction.executeWithoutResult(status -> {
            var version = jdbc.sql("PRAGMA user_version").query(Integer.class).single() + 1;
            for (var script = script(version); script.exists(); script = script(++version)) {
                var populator = new ResourceDatabasePopulator(script);
                populator.setSqlScriptEncoding(StandardCharsets.UTF_8.name());
                populator.execute(dataSource);
                jdbc.sql("PRAGMA user_version = " + version).update();
            }
        });
    }

    private static ClassPathResource script(int version) {
        return new ClassPathResource("schema/" + version + ".sql");
    }
}
