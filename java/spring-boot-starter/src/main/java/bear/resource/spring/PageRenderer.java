package bear.resource.spring;

import bear.resource.BodyTree;
import bear.resource.Resource;
import bear.resource.Response;
import jakarta.servlet.http.HttpServletResponse;
import java.util.LinkedHashMap;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.web.servlet.ModelAndView;

/**
 * A page resource as the view of its path: {@code page://self/todos} is {@code templates/page/todos.html}.
 *
 * <p>A request that is refused, on any page, is {@code templates/problem.html}, with the names of the problem.
 *
 * <p>The template sees the names of the body as the API gives them, and an embedded resource under its rel. One that was
 * refused is not there, so that {@code th:if="${author}"} tells it from an author.
 */
final class PageRenderer {
    private final BodyTree trees;
    private final Places places;

    PageRenderer(BodyTree trees, Places places) {
        this.trees = trees;
        this.places = places;
    }

    Object render(Response response, HttpServletResponse http) {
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

        return model;
    }
}
