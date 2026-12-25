package street.web;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;

/** Nobody logs in. The forms of the pages carry a CSRF token; the API has no page to put one in. */
@Configuration
class SecurityConfiguration {
    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, @Value("${bear.resource.http.app:}") String api) throws Exception {
        http.authorizeHttpRequests(requests -> requests.anyRequest().permitAll());
        if (!api.isEmpty()) {
            http.csrf(csrf -> csrf.ignoringRequestMatchers(api + "/**"));
        }

        return http.build();
    }
}
