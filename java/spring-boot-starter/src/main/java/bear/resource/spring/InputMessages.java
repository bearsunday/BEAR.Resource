package bear.resource.spring;

import bear.resource.AppUri;
import bear.resource.InputError;
import bear.resource.ResourceException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.springframework.context.MessageSource;
import org.springframework.context.support.DefaultMessageSourceResolvable;

/**
 * The errors of an input in the words of the application, from {@code messages.properties}.
 *
 * <p>For the {@code comment} of {@code app://self/request-reject} that is too long, the first of these:
 * {@code input.request-reject.comment.maxLength}, {@code input.request-reject.comment}, {@code input.comment.maxLength},
 * {@code input.comment}, {@code input.*.maxLength}, {@code input}. Without any, the error keeps its own message.
 * The {@code errorMessage} of a schema comes before the last two, which name no field.
 * The number of a value in a list is not part of the names: {@code tags.0} is {@code input.tags}.
 */
final class InputMessages {
    private final MessageSource messages;

    InputMessages(MessageSource messages) {
        this.messages = messages;
    }

    /** A field that breaks two rules with the same sentence is there once. */
    List<InputError> of(ResourceException e, Locale locale) {
        var errors = new ArrayList<InputError>();
        for (var error : e.errors()) {
            var message = messages.getMessage(new DefaultMessageSourceResolvable(codes(e.resource(), error, SchemaRefusal.says(e, error)), error.message()), locale);
            if (errors.stream().noneMatch(said -> said.field().equals(error.field()) && said.message().equals(message))) {
                errors.add(new InputError(error.field(), error.type(), message));
            }
        }

        return errors;
    }

    private static String[] codes(String resource, InputError error, boolean isSaid) {
        var codes = new ArrayList<String>();
        var field = error.field().replaceAll("\\.\\d+(?=\\.|$)", "");
        if (!field.isEmpty()) {
            if (!resource.isEmpty()) {
                var path = AppUri.parse(resource).path().substring(1).replace('/', '.');
                codes.add("input." + path + "." + field + "." + error.type());
                codes.add("input." + path + "." + field);
            }

            codes.add("input." + field + "." + error.type());
            codes.add("input." + field);
        }

        // What is said of any field is not nearer than the sentence the schema has for this one
        if (!isSaid) {
            codes.add("input.*." + error.type());
            codes.add("input");
        }

        return codes.toArray(String[]::new);
    }
}
