package event.security;

import event.domain.SampleData;
import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Map;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.csrf.XorCsrfTokenRequestAttributeHandler;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter.ReferrerPolicy;
import tools.jackson.databind.json.JsonMapper;

/** The paths of the attendees are open and named here; everything else needs a sign-in. CSRF protection is for both. */
@Configuration
@EnableMethodSecurity
class SecurityConfig {
    private static final String[] ATTENDEES = {"/", "/events", "/event", "/applications", "/application", "/application-cancel", "/css/**"};
    /** The path of the API, such as /api; empty without one. */
    private final String api;
    private final JsonMapper json;

    SecurityConfig(@Value("${bear.resource.http.app:}") String api, JsonMapper json) {
        this.api = api;
        this.json = json;
    }

    /** A browser asks for the icon by itself. The chains below would give it a session of its own, which would replace the user's. */
    @Bean
    @Order(0)
    SecurityFilterChain icon(HttpSecurity http) {
        return http.securityMatcher("/favicon.ico").authorizeHttpRequests(requests -> requests.anyRequest().permitAll()).build();
    }

    /** Until the sign-in of the company is connected (oauth2Login goes here), no organizer can sign in. */
    @Bean
    @Profile("!dev-login")
    SecurityFilterChain closed(HttpSecurity http) {
        return common(http)
                .exceptionHandling(handling -> handling.authenticationEntryPoint(unauthorized()))
                .build();
    }

    /** Signs in as one of the organizers of the Fake data, without a password. */
    @Bean
    @Profile("dev-login")
    SecurityFilterChain developmentLogin(HttpSecurity http, SignIn signIn, SampleData data) {
        LoggerFactory.getLogger(SecurityConfig.class).warn("dev-login: anyone can sign in as anyone. For development only.");
        if (!api.isEmpty()) {
            http.exceptionHandling(handling -> handling.defaultAuthenticationEntryPointFor(unauthorized(), this::isApi));
        }

        return common(http)
                .authenticationProvider(new DevelopmentLogin(signIn, data))
                .formLogin(form -> form.loginPage("/login").usernameParameter("email").defaultSuccessUrl("/organizer-events").permitAll())
                .logout(logout -> logout.logoutSuccessUrl("/events"))
                .build();
    }

    private HttpSecurity common(HttpSecurity http) {
        // Reads the token before the page is written: a long page is sent before its form, and then it is too late for a session
        var tokens = new XorCsrfTokenRequestAttributeHandler();
        tokens.setCsrfRequestAttributeName(null);

        return http
                .authorizeHttpRequests(requests -> requests
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        .requestMatchers(ATTENDEES).permitAll()
                        .requestMatchers(Arrays.stream(ATTENDEES).map(path -> api + path).toArray(String[]::new)).permitAll()
                        .anyRequest().authenticated())
                .csrf(csrf -> csrf.csrfTokenRequestHandler(tokens))
                // The token of an application is in its URL
                .headers(headers -> headers.referrerPolicy(referrer -> referrer.policy(ReferrerPolicy.NO_REFERRER)))
                .exceptionHandling(handling -> handling.accessDeniedHandler(forbidden()));
    }

    private AuthenticationEntryPoint unauthorized() {
        return (request, response, e) -> refuse(request, response, 401, "ログインしてください");
    }

    /** Only CSRF protection refuses this way. */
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
