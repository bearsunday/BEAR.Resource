package event;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.security.autoconfigure.UserDetailsServiceAutoConfiguration;

/** No user of Spring Security's own: the users are the ones in the organizers table. */
@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class)
public class EventApplication {
    public static void main(String[] args) {
        SpringApplication.run(EventApplication.class, args);
    }
}
