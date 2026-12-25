package clinic.domain;

import java.io.Serializable;

/** Someone who signs in: a patient, or a person of the reception. */
public record User(int id, String name, String phone, Role role) implements Serializable {
    public boolean isPatient() {
        return role == Role.PATIENT;
    }

    public boolean isReception() {
        return role == Role.RECEPTION;
    }
}
