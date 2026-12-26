package com.pessimisticit.scarcity.auth.jwt;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;

/** A file holding the signing key as {@link Pkcs8Pem}. */
public record PrivateKeyFile(Path path) {

    /**
     * Reads the file and derives the key pair ({@link Pkcs8Pem#keyPair}).
     *
     * @throws InvalidKeyFileException if the file is missing, unreadable or not a usable RSA key
     */
    public KeyPair keyPair() {
        String pem;
        try {
            pem = Files.readString(path, StandardCharsets.US_ASCII);
        } catch (IOException e) {
            throw new InvalidKeyFileException("Cannot read JWT private key file " + path + ": " + e, e);
        }
        try {
            return new Pkcs8Pem(pem).keyPair();
        } catch (InvalidKeyFileException e) {
            throw new InvalidKeyFileException("Invalid JWT private key file " + path + ": " + e.getMessage(), e);
        }
    }
}
