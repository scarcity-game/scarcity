package com.pessimisticit.scarcity.auth.jwt;

import java.security.GeneralSecurityException;
import java.security.KeyPair;
import java.security.KeyPairGenerator;

/** A signing key of {@code bits} bits that lives only as long as the process. */
public record EphemeralKey(int bits) {

    /** The size of the key made when none is configured. */
    public static final int BITS = 3072;

    /** A new key pair on every call. */
    public KeyPair generate() {
        try {
            KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(bits);
            return generator.generateKeyPair();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Cannot generate RSA key pair", e);
        }
    }
}
