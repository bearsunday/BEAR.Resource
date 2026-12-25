package street.web;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.view.AbstractView;
import tools.jackson.databind.json.JsonMapper;

/** The notice feed as HAL. The homepage expands goNotice with the noticeId of each notice, relative to the feed. */
@Component("page/notice-feed")
class NoticeFeedView extends AbstractView {
    private final JsonMapper json;

    NoticeFeedView(JsonMapper json) {
        this.json = json;
        setContentType("application/hal+json");
    }

    @Override
    protected void renderMergedOutputModel(
            Map<String, @Nullable Object> model, HttpServletRequest request, HttpServletResponse response) throws IOException {
        response.setContentType(getContentType());
        response.setHeader("Access-Control-Allow-Origin", "*");
        var feed = new LinkedHashMap<String, @Nullable Object>();
        feed.put("notices", model.get("notices"));
        feed.put("_links", Map.of(
                "self", Map.of("href", "/notice-feed"),
                "goNotice", Map.of("href", "/notice{?noticeId}", "templated", true)));
        json.writeValue(response.getOutputStream(), feed);
    }
}
