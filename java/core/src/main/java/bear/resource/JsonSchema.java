package bear.resource;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** The JSON Schemas a resource method keeps to. The core only declares them; the Spring Boot starter validates. */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface JsonSchema {
    /** The schema of the body, such as {@code todo.json}. A body that breaks it is a fault of the server: 500. */
    String value() default "";

    /** The schema of the parameters, such as {@code todo_create.json}. Parameters that break it are refused: 400. */
    String params() default "";
}
