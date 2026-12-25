package bear.resource;

import java.lang.annotation.ElementType;
import java.lang.annotation.Repeatable;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Another resource that is part of the state a resource method returns.
 *
 * <p>It is requested with GET after the method, unless the method refused, and stands beside the body in
 * {@link Response#embedded()}, so the body keeps its type.
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Repeatable(Embeds.class)
public @interface Embed {
    /**
     * The rel by which the state of the embedded resource becomes the state of this one, its code and headers included.
     *
     * <p>A header this resource sets itself stays. {@code ETag}, {@code Cache-Control} and the like are of the embedded
     * resource alone and are not taken over, except that a private one makes this answer {@code no-store}.
     */
    String SELF = "_self";

    String rel();

    /** A URI template filled with the arguments of the method, and with the body for a name the method does not take. */
    String src();
}
