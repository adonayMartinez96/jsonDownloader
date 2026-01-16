package com.grupoconsiti.emailextractor.exception;

/**
 * Custom exception for email connection errors.
 */
public class EmailConnectionException extends RuntimeException {

    public EmailConnectionException(String message) {
        super(message);
    }

    public EmailConnectionException(String message, Throwable cause) {
        super(message, cause);
    }
}
