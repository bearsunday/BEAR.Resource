package clinic.security;

import clinic.domain.User;
import clinic.domain.UserQuery;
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
import org.springframework.security.core.Authentication;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.authentication.SavedRequestAwareAuthenticationSuccessHandler;
import tools.jackson.databind.json.JsonMapper;

/** The slots are open to all and named here; everything else needs a sign-in. Who may do what, the resources say. */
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

    /** Until a real sign-in is connected, nobody can sign in. */
    @Bean
    @Profile("!dev-login")
    SecurityFilterChain closed(HttpSecurity http) {
        return common(http)
                .exceptionHandling(handling -> handling.authenticationEntryPoint(unauthorized()))
                .build();
    }

    /** Signs in as one of the sample users, without a password. */
    @Bean
    @Profile("dev-login")
    SecurityFilterChain developmentLogin(HttpSecurity http, UserQuery users) {
        LoggerFactory.getLogger(SecurityConfig.class).warn("dev-login: anyone can sign in as anyone. For development only.");
        if (!api.isEmpty()) {
            http.exceptionHandling(handling -> handling.defaultAuthenticationEntryPointFor(unauthorized(), this::isApi));
        }

        return common(http)
                .authenticationProvider(new DevelopmentLogin(users))
                .formLogin(form -> form.loginPage("/login").usernameParameter("userId").successHandler(new BackToWork()).permitAll())
                .logout(logout -> logout.logoutSuccessUrl("/slots"))
                .build();
    }

    /** Back to the page that asked for the sign-in, such as the questionnaire of a slot, or else to the first page of the role. */
    private static final class BackToWork extends SavedRequestAwareAuthenticationSuccessHandler {
        @Override
        protected String determineTargetUrl(HttpServletRequest request, HttpServletResponse response, Authentication authentication) {
            return authentication.getPrincipal() instanceof User user && user.isReception() ? "/day" : "/my-bookings";
        }
    }

    private HttpSecurity common(HttpSecurity http) {
        return http
                .authorizeHttpRequests(requests -> requests
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        // A browser asks for the icon by itself. Sent to the sign-in, it would get a session of its own and replace the user's
                        .requestMatchers("/", "/slots", "/css/**", "/favicon.ico").permitAll()
                        .anyRequest().authenticated())
                .exceptionHandling(handling -> handling.accessDeniedHandler(forbidden()));
    }

    private AuthenticationEntryPoint unauthorized() {
        return (request, response, e) -> refuse(request, response, 401, "ログインしてください");
    }

    /** What CSRF protection refuses comes here; a resource answers by itself. */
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
