package bear.mediaquery.app;

import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableAutoConfiguration
public class App {
    /** The service {@link TaskFactory} takes. */
    public record Greeting(String text) {
    }

    @Bean
    Greeting greeting() {
        return new Greeting("Hello ");
    }
}
