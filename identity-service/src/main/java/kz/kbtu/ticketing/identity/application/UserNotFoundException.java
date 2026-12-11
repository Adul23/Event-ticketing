package kz.kbtu.ticketing.identity.application;

/** Mapped to 404. */
public class UserNotFoundException extends RuntimeException {

    public UserNotFoundException(String id) {
        super("User " + id + " not found");
    }
}
