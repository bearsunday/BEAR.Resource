package bear.resource;

import java.lang.annotation.ElementType;
import java.lang.annotation.Repeatable;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** A transition that can follow the state a resource method returns. */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Repeatable(Links.class)
public @interface Link {
    String rel();

    /** A URI template filled with the body of the response, such as {@code app://self/todo{?todoId}}. */
    String href();

    Method method() default Method.GET;

    /** The name of the tree this link is part of, which {@code #link=crawl:name} puts together. */
    String crawl() default "";

    /**
     * Reads what this link leads to from all the rows of a {@link #crawl()} at once. Without it, each row requests the resource.
     *
     * <p>In Spring, it is the type of one bean.
     */
    @SuppressWarnings("rawtypes")
    Class<? extends DataLoader> loader() default DataLoader.class;
}
