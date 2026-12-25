package lending.domain;

public record User(int id, String name, String phone, Role role) {
    public enum Role { BORROWER, STAFF }

    public boolean isStaff() {
        return role == Role.STAFF;
    }
}
