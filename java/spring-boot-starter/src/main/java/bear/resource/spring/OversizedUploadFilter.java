package bear.resource.spring;

import bear.resource.AppUri;
import bear.resource.BodyTree;
import bear.resource.Method;
import bear.resource.Resource;
import bear.resource.Response;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Locale;
import java.util.Map;
import org.apache.tomcat.util.http.InvalidParameterException;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.MessageSource;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.View;
import org.springframework.web.servlet.ViewResolver;
import org.springframework.web.servlet.view.ContentNegotiatingViewResolver;
import tools.jackson.databind.json.JsonMapper;

/**
 * Refuses a form that Tomcat will not read, because it is larger than {@code spring.servlet.multipart} allows, in the
 * words of the application: as HAL, or with {@code templates/problem.html}.
 *
 * <p>The page is made before Spring Security runs, so it does not know who is signed in. An application that has no words
 * for it gets the error page of Spring Boot, {@code templates/error.html}, as without this filter.
 */
final class OversizedUploadFilter extends OncePerRequestFilter {
    private static final String CODE = "upload.tooLarge";

    private final String scheme;
    private final ObjectProvider<OversizedUpload> refusal;
    private final MessageSource messages;
    private final ObjectProvider<HalRenderer> hal;
    private final ObjectProvider<BodyTree> trees;
    private final ObjectProvider<JsonMapper> json;
    private final ObjectProvider<ViewResolver> views;

    /** The beans are looked up only when a form is refused: a filter is made before most of the application. */
    OversizedUploadFilter(
            String scheme,
            ObjectProvider<OversizedUpload> refusal,
            MessageSource messages,
            ObjectProvider<HalRenderer> hal,
            ObjectProvider<BodyTree> trees,
            ObjectProvider<JsonMapper> json,
            ObjectProvider<ViewResolver> views) {
        this.scheme = scheme;
        this.refusal = refusal;
        this.messages = messages;
        this.hal = hal;
        this.trees = trees;
        this.json = json;
        this.views = views;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        var failure = failure(request);
        if (failure == null) {
            chain.doFilter(request, response);

            return;
        }

        var tooLarge = failure.getErrorCode() == HttpServletResponse.SC_REQUEST_ENTITY_TOO_LARGE;
        var refused = tooLarge ? refusal(request.getLocale()) : null;
        if (refused == null) {
            throw failure;
        }

        var answer = new Response(Method.POST, AppUri.parse(scheme + "://self/"), refused, Map.of());
        response.setStatus(answer.code());
        if (scheme.equals("app")) {
            refused.headers().forEach(response::addHeader);
            response.setContentType("application/hal+json");
            json.getObject().writeValue(response.getOutputStream(), hal.getObject().render(answer));
        } else {
            show(answer, request, response);
        }
    }

    /** Why Tomcat did not read the form. It says so only to the first who asks, so this must not be dropped. */
    private static @Nullable InvalidParameterException failure(HttpServletRequest request) {
        var type = request.getContentType();
        if (type == null || !type.toLowerCase(Locale.ROOT).startsWith("multipart/form-data")) {
            return null;
        }

        try {
            request.getParameterMap();

            return null;
        } catch (InvalidParameterException e) {
            return e;
        }
    }

    private @Nullable Resource<?> refusal(Locale locale) {
        var own = refusal.getIfAvailable();
        if (own != null) {
            return own.refuse();
        }

        var message = messages.getMessage(CODE, null, scheme.equals("app") ? "The upload is too large" : null, locale);

        return message == null ? null : Resource.refused(HttpServletResponse.SC_REQUEST_ENTITY_TOO_LARGE, Map.of("message", message));
    }

    private void show(Response answer, HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        if (!(new PageRenderer(trees.getObject()).render(answer, request, response) instanceof ModelAndView page) || page.getViewName() == null) {
            throw new IllegalStateException("OversizedUpload redirects instead of refusing");
        }

        try {
            view(page.getViewName(), request.getLocale()).render(page.getModel(), request, response);
        } catch (ServletException | IOException | RuntimeException e) {
            throw e;
        } catch (Exception e) {
            throw new ServletException(e);
        }
    }

    private View view(String name, Locale locale) throws Exception {
        for (var resolver : views.orderedStream().toList()) {
            // That one only chooses between the others, and only inside a DispatcherServlet
            var view = resolver instanceof ContentNegotiatingViewResolver ? null : resolver.resolveViewName(name, locale);
            if (view != null) {
                return view;
            }
        }

        throw new IllegalStateException("No view " + name);
    }
}
