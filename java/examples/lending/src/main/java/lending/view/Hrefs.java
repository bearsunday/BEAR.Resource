package lending.view;

import bear.resource.AppUri;
import java.util.LinkedHashMap;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

/** A link with conditions. {@code @{/equipments(startOn=${startOn})}} of Thymeleaf keeps the name of a condition nobody chose. */
@Component
public class Hrefs {
    /** @param query without what is null or false */
    public String to(String path, Map<String, @Nullable Object> query) {
        var chosen = new LinkedHashMap<String, String>();
        query.forEach((name, value) -> {
            if (value != null && !Boolean.FALSE.equals(value)) {
                chosen.put(name, value.toString());
            }
        });

        return AppUri.parse("page://self" + path).withQuery(chosen).pathAndQuery();
    }
}
