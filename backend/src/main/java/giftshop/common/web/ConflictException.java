package giftshop.common.web;

/** The request clashes with existing data, e.g. a web address already in use. Answered as 409. */
public class ConflictException extends RuntimeException {

    public ConflictException(String message) {
        super(message);
    }
}
