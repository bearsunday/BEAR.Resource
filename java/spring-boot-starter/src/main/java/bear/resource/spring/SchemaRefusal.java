package bear.resource.spring;

import bear.resource.InputError;
import java.util.List;

/** Goes as the cause with the errors of a schema, and tells which of them are in a sentence of the application. */
final class SchemaRefusal extends RuntimeException {
    private final List<InputError> said;

    SchemaRefusal(String message, List<InputError> said) {
        super(message, null, false, false);
        this.said = List.copyOf(said);
    }

    static boolean says(Throwable refused, InputError error) {
        return refused.getCause() instanceof SchemaRefusal refusal && refusal.said.contains(error);
    }
}
