package approval.domain;

/** Who is asking. The resources learn it only from here, so a test can put anyone in. */
@FunctionalInterface
public interface CurrentUser {
    /** @throws bear.resource.ResourceException 401 when nobody is signed in */
    User get();
}
