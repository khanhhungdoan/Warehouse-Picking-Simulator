package com.picksim.api.error;

/** The request is well-formed but does not fit the data, for example a shelf that does not exist. */
public class InvalidRequestException extends RuntimeException {
    public InvalidRequestException(String message) {
        super(message);
    }
}
