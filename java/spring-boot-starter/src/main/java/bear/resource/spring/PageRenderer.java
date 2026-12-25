package bear.resource.spring;

import bear.resource.BodyTree;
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

    PageRenderer(BodyTree trees) {
        this.trees = trees;
    }

    Object render(Response response, HttpServletResponse http) {
        if (response.resource().location() != null) {
            var redirect = ResponseEntity.status(response.code());
            response.resource().headers().forEach(redirect::header);

            return redirect.build();
        }

        var view = new ModelAndView(response.resource().isError() ? "problem" : "page" + response.uri().path(), model(response));
        response.resource().headers().forEach(http::addHeader);
        view.setStatus(HttpStatusCode.valueOf(response.code()));

        return view;
    }

    private Map<String, @Nullable Object> model(Response response) {
        var model = new LinkedHashMap<String, @Nullable Object>();
        if (trees.of(response.content()) instanceof Map<?, ?> body) {
            body.forEach((name, value) -> model.put(String.valueOf(name), value));
        }

        response.embedded().forEach((rel, resource) -> {
            if (!resource.resource().isError()) {
                model.put(rel, model(resource));
            }
        });

        return model;
    }
}
