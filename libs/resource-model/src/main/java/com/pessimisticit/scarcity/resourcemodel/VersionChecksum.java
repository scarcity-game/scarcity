package com.pessimisticit.scarcity.resourcemodel;

import java.util.Map;

/**
 * The version checksum (docs/resources.md, "Versions"): the sum, modulo 2³², of
 * {@code low32(id) × version} over a set of resources, where {@code low32(id)} is the id's last 8 hex
 * digits read as an unsigned 32-bit number. Java's {@code int} arithmetic wraps modulo 2³², as
 * TypeScript's {@code Math.imul} and {@code >>> 0} do, so both sides agree bit for bit. Order doesn't
 * matter, so a holder adds and subtracts terms as versions change.
 */
public record VersionChecksum(int sum) {

    private static final int HEX_DIGITS = 8;

    /** One resource's term: {@code low32(id) × version} modulo 2³². */
    public static int term(String id, long version) {
        if (id.length() < HEX_DIGITS) {
            throw new IllegalArgumentException("not a resource id: " + id);
        }
        int low = Integer.parseUnsignedInt(id, id.length() - HEX_DIGITS, id.length(), 16);
        return low * (int) version;
    }

    /** The checksum of {@code versions} (id to version). */
    public static VersionChecksum of(Map<String, Long> versions) {
        int sum = 0;
        for (Map.Entry<String, Long> e : versions.entrySet()) {
            sum += term(e.getKey(), e.getValue());
        }
        return new VersionChecksum(sum);
    }

    /** As it is sent: 8 lowercase hex digits, unsigned. */
    public String hex() {
        return String.format("%08x", sum);
    }
}
