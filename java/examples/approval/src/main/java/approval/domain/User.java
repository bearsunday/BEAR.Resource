package approval.domain;

import java.io.Serializable;

/** Someone of the company who signed in. */
public record User(int id, String name, boolean isApprover) implements Serializable {
}
