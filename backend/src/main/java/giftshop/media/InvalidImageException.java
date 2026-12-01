package giftshop.media;

import giftshop.common.web.InvalidRequestException;

/** The uploaded file is not an image we accept. The message is shown to the admin. */
public class InvalidImageException extends InvalidRequestException {

    public InvalidImageException(String message) {
        super(message);
    }

    public InvalidImageException(String message, Throwable cause) {
        super(message, cause);
    }
}
