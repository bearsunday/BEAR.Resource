package bear.resource.spring;

import bear.resource.ResourceException;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.web.error.ErrorAttributeOptions;
import org.springframework.boot.webmvc.error.DefaultErrorAttributes;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.web.context.request.WebRequest;

/** What Spring Boot tells the error page, and {@code errors}: the field, type and message of each error of an input. */
final class InputErrorAttributes extends DefaultErrorAttributes {
    private final InputMessages messages;

    InputErrorAttributes(InputMessages messages) {
        this.messages = messages;
    }

    @Override
    public Map<String, @Nullable Object> getErrorAttributes(WebRequest request, ErrorAttributeOptions options) {
        var attributes = super.getErrorAttributes(request, options);
        for (Throwable e = getError(request); e != null; e = e.getCause()) {
            if (e instanceof ResourceException refused && !refused.errors().isEmpty()) {
                attributes.put("errors", messages.of(refused, LocaleContextHolder.getLocale()));

                break;
            }
        }

        return attributes;
    }
}
