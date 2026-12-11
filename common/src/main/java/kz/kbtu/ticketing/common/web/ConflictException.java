package kz.kbtu.ticketing.common.web;

/** -> 409 Conflict: the resource is not in a state that allows this change. */
public class ConflictException extends RuntimeException {

    public ConflictException(String message) {
        super(message);
    }
}
