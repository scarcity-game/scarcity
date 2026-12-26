package com.pessimisticit.scarcity.auth.user;

/** One violation of a validation {@code 400}; its components are the wire keys. */
public record FieldError(String field, String message) {
}
