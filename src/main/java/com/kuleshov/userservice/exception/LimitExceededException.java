package com.kuleshov.userservice.exception;

//409
public class LimitExceededException extends RuntimeException {
    public LimitExceededException(String message) {
        super(message);
    }
}
