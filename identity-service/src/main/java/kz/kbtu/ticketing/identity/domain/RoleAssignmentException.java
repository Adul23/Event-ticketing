package kz.kbtu.ticketing.identity.domain;

/** Business rule broken: mapped to 422. */
public class RoleAssignmentException extends RuntimeException {

    public RoleAssignmentException(String message) {
        super(message);
    }
}
