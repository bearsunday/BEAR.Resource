package event.domain;

import java.io.Serializable;

/** Someone of the company who signed in. */
public record Organizer(int id, String name) implements Serializable {
}
