package kz.kbtu.ticketing.identity.application;

/** Mapped to 409: the email is already taken. */
public class EmailAlreadyRegisteredException extends RuntimeException {

    public EmailAlreadyRegisteredException(String email) {
        super("Email " + email + " is already registered");
    }
}
