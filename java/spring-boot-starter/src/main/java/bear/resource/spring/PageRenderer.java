package bear.resource.spring;

import bear.resource.BodyTree;
import bear.resource.BodyValues;
import bear.resource.LinkTemplate;
import bear.resource.Resource;
import bear.resource.Response;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.servlet.ModelAndView;

/**
 * A page resource as the view of its path: {@code page://self/todos} is {@code templates/page/todos.html}.
 *
 * <p>A request that is refused, on any page, is {@code templates/problem.html}, with the names of the problem.
 *
 * <p>A page with an {@code ETag} answers 304 without drawing the view. It has one only when the page itself says so, not
 * the resource it shows: the view may add what is only for its reader, such as the CSRF token of a form.
 *
 * <p>The template sees the names of the body as the API gives them, and an embedded resource under its rel. One that was
 * refused is not there, so that {@code th:if="${author}"} tells it from an author.
 *
 * <p>{@code ${_links.doSubmitRequest}} is null when the state withholds it, and otherwise has the {@code href} and the {@code method} it
 * declares. An app link leads to the page of the same path, as a page passes a form on to the app resource:
 * {@code <form th:if="${_links.doSubmitRequest}" th:action="${_links.doSubmitRequest.href}" method="post">}. What the body
 * does not fill is not in the {@code href}: a form has a field for it.
 */
final class PageRenderer {
    private final BodyTree trees;
    private final Places places;

    PageRenderer(BodyTree trees, Places places) {
        this.trees = trees;
        this.places = places;
    }

    Object render(Response response, HttpServletRequest request, HttpServletResponse http) {
        var resource = response.resource();
        if (resource.isError()) {
            return refusal(resource, http);
        }

        // It says where the page is, or that there is none
        if (resource.location() != null || resource.code() >= 300 || resource.code() == 204) {
            var redirect = ResponseEntity.status(resource.code());
            places.headers(response).forEach(redirect::header);

            return redirect.build();
        }

        var headers = new HttpHeaders();
        resource.headers().forEach(headers::add);
        if (response.code() == 200 && headers.getETag() != null
                && new ServletWebRequest(request).checkNotModified(headers.getETag(), headers.getLastModified())) {
            return ResponseEntity.status(HttpStatus.NOT_MODIFIED).headers(headers).build();
        }

        return view("page" + response.uri().path(), model(response), resource, http);
    }

    ModelAndView refusal(Resource<?> refused, HttpServletResponse http) {
        return view("problem", body(refused.content()), refused, http);
    }

    private static ModelAndView view(String name, Map<String, @Nullable Object> model, Resource<?> resource, HttpServletResponse http) {
        var view = new ModelAndView(name, model);
        resource.headers().forEach(http::addHeader);
        view.setStatus(HttpStatusCode.valueOf(resource.code()));

        return view;
    }

    private Map<String, @Nullable Object> body(@Nullable Object content) {
        var model = new LinkedHashMap<String, @Nullable Object>();
        if (trees.of(content) instanceof Map<?, ?> body) {
            body.forEach((name, value) -> model.put(String.valueOf(name), value));
        }

        return model;
    }

    private Map<String, @Nullable Object> model(Response response) {
        var model = body(response.content());
        response.embedded().forEach((rel, resource) -> {
            if (!resource.resource().isError()) {
                model.put(rel, model(resource));
            }
        });
        model.put("_links", links(response));

        return model;
    }

    private Map<String, @Nullable Map<String, String>> links(Response response) {
        var values = BodyValues.of(response.origin());
        var links = new LinkedHashMap<String, @Nullable Map<String, String>>();
        // Null, and not absent: a template that names a rel nobody declares fails, as with any other name
        response.resource().withheld().forEach(rel -> links.put(rel, null));
        for (var link : response.links()) {
            links.put(link.rel(), Map.of(
                    "href", places.at("page", LinkTemplate.parse(link.href()).expand(values).pathAndQuery()),
                    "method", link.method().name().toLowerCase(Locale.ROOT)));
        }

        return links;
    }
}
