package bear.resource;

import java.lang.reflect.Parameter;

/** Turns the text of a URI into the type a parameter declares. A failure is answered with 400. */
@FunctionalInterface
public interface ParameterConverter {
    Object convert(String value, Parameter parameter);
}
