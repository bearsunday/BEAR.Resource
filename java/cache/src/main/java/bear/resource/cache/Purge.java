package bear.resource.cache;

import java.lang.annotation.ElementType;
import java.lang.annotation.Repeatable;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Another {@link CacheableResource} resource that is out of date after this method succeeds.
 *
 * <p>The resource itself needs no declaration, nor do the resources that depend on the one named here.
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Repeatable(Purges.class)
public @interface Purge {
    /**
     * A URI template filled with the arguments of the method, and with the body for a name the method does not take.
     * A list purges one URI for each value.
     *
     * <p>A parameter that is not named is any value: {@code app://self/shop{?shopId}} is every page of that shop, and
     * {@code app://self/notices} every page of the notices.
     */
    String uri();
}
