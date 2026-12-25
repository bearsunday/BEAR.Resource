package lending;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.security.autoconfigure.UserDetailsServiceAutoConfiguration;

/** No user of Spring Security's own: the users are the ones in the users table. */
@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class)
public class LendingApplication {
    public static void main(String[] args) {
        SpringApplication.run(LendingApplication.class, args);
    }
}
