package event.domain;

/** Which organizer is asking. The resources learn it only from here, so a test can put anyone in. */
@FunctionalInterface
public interface CurrentOrganizer {
    /** @throws bear.resource.ResourceException 401 when nobody is signed in */
    Organizer get();
}
