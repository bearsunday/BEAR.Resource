package bear.mediaquery;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.context.annotation.Bean;

/**
 * Answers the interfaces with {@link DbQuery} methods in the packages of the application.
 *
 * <p>{@code bear.media-query.sql-dir} is the classpath directory of the SQL files, {@code sql/} by default, and
 * {@code bear.media-query.packages} are more packages to look in.
 */
@AutoConfiguration
public class MediaQueryAutoConfiguration {
    @Bean
    static QueryInterfaceScanner queryInterfaceScanner() {
        return new QueryInterfaceScanner();
    }
}
