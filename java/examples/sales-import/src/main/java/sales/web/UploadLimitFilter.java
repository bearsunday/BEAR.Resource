package sales.web;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Locale;
import java.util.Map;
import org.apache.tomcat.util.http.InvalidParameterException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.thymeleaf.spring6.view.ThymeleafViewResolver;
import sales.domain.UploadRefusal;
import tools.jackson.databind.json.JsonMapper;

/**
 * Refuses a form that Tomcat will not read, because it is larger than spring.servlet.multipart allows.
 *
 * <p>It comes before Spring Security, which would be the first to read the form, for the CSRF token, and to fail. It
 * answers as the resource does; the error page of Spring Boot would try to read the form again.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
class UploadLimitFilter extends OncePerRequestFilter {
    private final boolean api;
    private final JsonMapper json;
    private final ThymeleafViewResolver pages;

    UploadLimitFilter(@Value("${bear.resource.http}") String scheme, JsonMapper json, ThymeleafViewResolver pages) {
        this.api = scheme.equals("app");
        this.json = json;
        this.pages = pages;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (isTooLarge(request)) {
            refuse(request, response);
        } else {
            chain.doFilter(request, response);
        }
    }

    private static boolean isTooLarge(HttpServletRequest request) {
        var type = request.getContentType();
        if (type == null || !type.toLowerCase(Locale.ROOT).startsWith("multipart/form-data")) {
            return false;
        }

        try {
            request.getParameterMap();

            return false;
        } catch (InvalidParameterException e) {
            if (e.getErrorCode() == HttpServletResponse.SC_REQUEST_ENTITY_TOO_LARGE) {
                return true;
            }

            throw e;
        }
    }

    private void refuse(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        var problem = Map.of("message", UploadRefusal.TOO_LARGE.message(), "reason", UploadRefusal.TOO_LARGE);
        response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
        if (api) {
            response.setContentType("application/hal+json");
            json.writeValue(response.getOutputStream(), problem);

            return;
        }

        try {
            pages.resolveViewName("problem", Locale.JAPAN).render(problem, request, response);
        } catch (ServletException | IOException | RuntimeException e) {
            throw e;
        } catch (Exception e) {
            throw new ServletException(e);
        }
    }
}
