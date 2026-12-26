package com.pessimisticit.scarcity.auth.jwt;

import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.PrivateKey;
import java.security.interfaces.RSAPrivateCrtKey;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.RSAPublicKeySpec;
import java.util.Base64;

/**
 * An RSA signing key as PKCS#8 PEM text. Uses only JCA. It holds a private key, so it is not a record:
 * the text never reaches a {@code toString}.
 */
public final class Pkcs8Pem {

    /** Minimum accepted modulus size. Production keys are 3072 bits. */
    public static final int MIN_BITS = 2048;

    private static final String BEGIN = "-----BEGIN PRIVATE KEY-----";
    private static final String END = "-----END PRIVATE KEY-----";

    private final String text;

    public Pkcs8Pem(String text) {
        this.text = text;
    }

    /**
     * The key pair: the private key of the PEM ({@code -----BEGIN PRIVATE KEY-----}) and the public key
     * derived from its modulus and public exponent.
     *
     * @throws InvalidKeyFileException if the text is not a usable RSA key
     */
    public KeyPair keyPair() {
        int begin = text.indexOf(BEGIN);
        int end = text.indexOf(END);
        if (begin < 0 || end < begin) {
            if (text.contains("-----BEGIN RSA PRIVATE KEY-----")) {
                throw new InvalidKeyFileException("PKCS#1 keys are not supported; convert with "
                        + "'openssl pkcs8 -topk8 -nocrypt' to get a '" + BEGIN + "' PEM");
            }
            throw new InvalidKeyFileException("expected a PKCS#8 PEM starting with '" + BEGIN + "'");
        }
        byte[] der;
        try {
            der = Base64.getMimeDecoder().decode(text.substring(begin + BEGIN.length(), end));
        } catch (IllegalArgumentException e) {
            throw new InvalidKeyFileException("PEM body is not valid base64", e);
        }
        try {
            KeyFactory factory = KeyFactory.getInstance("RSA");
            PrivateKey privateKey = factory.generatePrivate(new PKCS8EncodedKeySpec(der));
            if (!(privateKey instanceof RSAPrivateCrtKey crt)) {
                throw new InvalidKeyFileException("RSA private key lacks CRT parameters; cannot derive public key");
            }
            int bits = crt.getModulus().bitLength();
            if (bits < MIN_BITS) {
                throw new InvalidKeyFileException("RSA key is " + bits + " bits; need at least " + MIN_BITS);
            }
            RSAPublicKey publicKey = (RSAPublicKey) factory.generatePublic(
                    new RSAPublicKeySpec(crt.getModulus(), crt.getPublicExponent()));
            return new KeyPair(publicKey, crt);
        } catch (GeneralSecurityException e) {
            throw new InvalidKeyFileException("not a PKCS#8 RSA private key (" + e.getMessage() + ")", e);
        }
    }
}
