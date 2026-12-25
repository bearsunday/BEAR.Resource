package bear.resource.cache;

import java.lang.annotation.ElementType;
import java.lang.annotation.Repeatable;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * A {@link CacheableResource} whose data {@code onGet} shows without requesting it: when that one is out of date, so is
 * this one.
 *
 * <p>Needed only for that. What is embedded, or read through the client, is known without a declaration.
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Repeatable(DependsOnResources.class)
public @interface DependsOnResource {
    /**
     * A URI template filled as that of {@link Purge}: {@code app://self/notice?noticeId={noticeIds}} is one notice for
     * each value of the list {@code noticeIds} of the body. Each is one more look into the cache for every request.
     *
     * <p>It names one state, as a request does: a parameter that is not named has its default.
     */
    String uri();
}
