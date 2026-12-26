package com.pessimisticit.scarcity.auth.jwt;

/** The configured signing key can't be used; it fails startup. */
public final class InvalidKeyFileException extends RuntimeException {
    InvalidKeyFileException(String message) {
        super(message);
    }

    InvalidKeyFileException(String message, Throwable cause) {
        super(message, cause);
    }
}
