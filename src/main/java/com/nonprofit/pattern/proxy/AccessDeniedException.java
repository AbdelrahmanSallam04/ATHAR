package com.nonprofit.pattern.proxy;

/** Thrown by AdminServiceProxy when the signed-in user is not allowed to run an admin operation. */
public class AccessDeniedException extends RuntimeException {

    public AccessDeniedException(String message) {
        super(message);
    }
}
