package bear.resource.spring;

import bear.resource.ResourceRegistry;
import jakarta.servlet.FilterChain;
import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Collections;
import java.util.Enumeration;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Has the error page of the application answer for the API in JSON and for a page in HTML, whatever the client says it
 * takes: a browser that opens a path of the API, or a program that sends a form. Only on the way to that page.
 */
final class ErrorFormatFilter extends OncePerRequestFilter {
    private final Places places;
    private final ObjectProvider<ResourceRegistry> registry;

    ErrorFormatFilter(Places places, ObjectProvider<ResourceRegistry> registry) {
        this.places = places;
        this.registry = registry;
    }

    @Override
    protected boolean shouldNotFilterErrorDispatch() {
        return false;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        var uri = request.getAttribute(RequestDispatcher.ERROR_REQUEST_URI);
        var scheme = uri == null ? null : places.schemeOf(request, uri.toString(), registry.getObject());

        chain.doFilter(scheme == null ? request
                : new Accepting(request, scheme.equals("app") ? MediaType.APPLICATION_JSON_VALUE : MediaType.TEXT_HTML_VALUE), response);
    }

    private static final class Accepting extends HttpServletRequestWrapper {
        private final String type;

        Accepting(HttpServletRequest request, String type) {
            super(request);
            this.type = type;
        }

        @Override
        public @Nullable String getHeader(String name) {
            return name.equalsIgnoreCase(HttpHeaders.ACCEPT) ? type : super.getHeader(name);
        }

        @Override
        public Enumeration<String> getHeaders(String name) {
            return name.equalsIgnoreCase(HttpHeaders.ACCEPT) ? Collections.enumeration(Collections.singletonList(type)) : super.getHeaders(name);
        }
    }
}
