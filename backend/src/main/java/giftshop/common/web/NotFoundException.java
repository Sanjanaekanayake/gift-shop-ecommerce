package giftshop.common.web;

/** The requested record does not exist (or is hidden from this caller). Answered as 404. */
public class NotFoundException extends RuntimeException {

    public NotFoundException(String message) {
        super(message);
    }
}
