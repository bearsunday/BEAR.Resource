package lending.security;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.authorization.method.HandleAuthorizationDenied;

/** Only the staff. Anyone else is answered 403 instead of the method being called. */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@PreAuthorize("@access.isStaff()")
@HandleAuthorizationDenied(handlerClass = StaffOnlyAnswer.class)
public @interface StaffOnly {
}
