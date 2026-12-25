package bear.resource.cache;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * The state {@code onGet} returns is kept by its URI, until a write to this resource, to one it embeds or to one it
 * read through the client.
 *
 * <p><b>This says that the state is the same for everyone who may see it.</b> Everything that changes the state has to
 * be a parameter of {@code onGet}. Do not declare it on a resource that reads the logged-in user, the session, a cookie
 * or a request header, nor on one that reads such a resource. Nothing is kept without this declaration, and this
 * module cannot tell that a declaration is wrong.
 *
 * <p>These are never kept, declared or not: a code of 400 or more, a response with {@code Set-Cookie} or {@code Vary},
 * and a response whose own {@code Cache-Control} says {@code private} or {@code no-store}. The last is how a method
 * says at run time that this one answer is not for everyone.
 *
 * <p>The answer gets a {@code Last-Modified}, an {@code ETag} and, unless the method set one,
 * {@code Cache-Control: private, no-cache}. A write clears the cache of this application, not the ones of browsers and
 * CDNs, so they have to ask each time ({@code no-cache}) and mostly get a 304. It is {@code private} because the answer
 * may embed a resource that does depend on the user. With such an embed, one that is not {@code @Cacheable}, the
 * answer has neither ETag nor Last-Modified: they would not change with the embedded state.
 *
 * <p>On a page it says the same of the view: not for one with a form, whose CSRF token is of one session. A page
 * without it has no ETag, also when the resource it shows has one.
 *
 * <p>A method that is protected with the annotations of Spring Security is still checked on every request. An aspect
 * of your own is not, unless its {@code @Order} puts it before {@link ResourceCache#ORDER}. Do not declare it on a
 * resource that reads a protected one through the client: what one reader was given, or refused, would be kept for all.
 *
 * <p>The {@code @Cacheable} of Spring knows neither URIs nor dependencies; on a resource it is refused at the start.
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
public @interface CacheableResource {
}
