package giftshop.common.web;

/**
 * One form field holds a value that cannot be accepted, found after the field-by-field validation
 * (for example a "was" price lower than the price). Answered as 400 with the message under "errors".
 */
public class InvalidFieldException extends InvalidRequestException {

    private final String field;

    public InvalidFieldException(String field, String message) {
        super(message);
        this.field = field;
    }

    public String getField() {
        return field;
    }
}
