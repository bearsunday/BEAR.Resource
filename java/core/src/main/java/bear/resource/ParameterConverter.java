package bear.resource;

import java.lang.reflect.AnnotatedElement;

/** Turns one text of a request into the type a parameter declares. A failure is answered with 400. */
@FunctionalInterface
public interface ParameterConverter {
    /**
     * @param value one value. A {@code List<Integer>} is asked for value by value
     * @param type what the value becomes: the type of the parameter, or of what its list holds
     * @param parameter the parameter, for its annotations, such as {@code @DateTimeFormat}
     */
    Object convert(String value, Class<?> type, AnnotatedElement parameter);
}
