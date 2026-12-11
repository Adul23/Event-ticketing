package kz.kbtu.ticketing.common.web;

/** -> 404 Not Found. */
public class NotFoundException extends RuntimeException {

    public NotFoundException(String message) {
        super(message);
    }
}
