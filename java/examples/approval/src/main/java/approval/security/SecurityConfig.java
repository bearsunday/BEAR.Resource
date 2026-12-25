package approval.security;

import approval.domain.SampleData;
import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;
import tools.jackson.databind.json.JsonMapper;

/** Everything needs a sign-in, and CSRF protection stays as Spring Security has it. */
@Configuration
@EnableMethodSecurity
class SecurityConfig {
    /** The path of the API, such as /api; empty without one. */
    private final String api;
    private final JsonMapper json;

    SecurityConfig(@Value("${bear.resource.http.app:}") String api, JsonMapper json) {
        this.api = api;
        this.json = json;
    }

    /** Until the sign-in of the company is connected (oauth2Login goes here), nobody can sign in. */
    @Bean
    @Profile("!dev-login")
    SecurityFilterChain closed(HttpSecurity http) {
        return common(http)
                .exceptionHandling(handling -> handling.authenticationEntryPoint(unauthorized()))
                .build();
    }

    /** Signs in as one of the people of the Fake data, without a password. */
    @Bean
    @Profile("dev-login")
    SecurityFilterChain developmentLogin(HttpSecurity http, SignIn signIn, SampleData data) {
        LoggerFactory.getLogger(SecurityConfig.class).warn("dev-login: anyone can sign in as anyone. For development only.");
        if (!api.isEmpty()) {
            http.exceptionHandling(handling -> handling.defaultAuthenticationEntryPointFor(unauthorized(), this::isApi));
        }

        return common(http)
                .authenticationProvider(new DevelopmentLogin(signIn, data))
                .formLogin(form -> form.loginPage("/login").usernameParameter("email").defaultSuccessUrl("/requests").permitAll())
                .logout(logout -> logout.logoutSuccessUrl("/login"))
                .build();
    }

    private HttpSecurity common(HttpSecurity http) {
        return http
                .authorizeHttpRequests(requests -> requests
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        // A browser asks for the icon by itself. Sent to the sign-in, it would get a session of its own and replace the user's
                        .requestMatchers("/css/**", "/favicon.ico").permitAll()
                        .anyRequest().authenticated())
                .exceptionHandling(handling -> handling.accessDeniedHandler(forbidden()));
    }

    private AuthenticationEntryPoint unauthorized() {
        return (request, response, e) -> refuse(request, response, 401, "ログインしてください");
    }

    /** What CSRF protection refuses comes here; an approver-only resource answers by itself. */
    private AccessDeniedHandler forbidden() {
        return (request, response, e) -> refuse(request, response, 403, "送信を確かめられませんでした");
    }

    private boolean isApi(HttpServletRequest request) {
        return !api.isEmpty() && request.getRequestURI().startsWith(request.getContextPath() + api.replaceFirst("/$", "") + "/");
    }

    /** A page is shown by error.html. */
    private void refuse(HttpServletRequest request, HttpServletResponse response, int code, String message) throws IOException {
        if (!isApi(request)) {
            response.sendError(code);

            return;
        }

        response.setStatus(code);
        response.setContentType("application/hal+json");
        response.getOutputStream().write(json.writeValueAsString(Map.of("message", message)).getBytes(StandardCharsets.UTF_8));
    }
}
