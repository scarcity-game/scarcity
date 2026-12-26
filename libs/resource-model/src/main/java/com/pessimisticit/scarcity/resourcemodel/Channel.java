package com.pessimisticit.scarcity.resourcemodel;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.regex.Pattern;

/**
 * A {@code LISTEN/NOTIFY} channel (docs/resources.md, "Change notifications"): one per area for its
 * batches, {@code area_<32 hex>}, and {@link #TURNS} for every area's turn notices. An area id of the form
 * {@code area:<uuid>} gives the UUID's hex digits; any other id (tests use {@code area:1}) gives the first
 * 32 hex digits of its SHA-256. Either way the name is a plain lowercase identifier, safe to put in a
 * {@code LISTEN} statement, and within Postgres's 63 bytes; no other name can be constructed.
 */
public record Channel(String name) {

    private static final String TURNS_NAME = "resource_turns";
    private static final String PREFIX = "area_";
    private static final Pattern UUID_ID =
            Pattern.compile("area:([0-9a-f]{8})-([0-9a-f]{4})-([0-9a-f]{4})-([0-9a-f]{4})-([0-9a-f]{12})");
    private static final Pattern NAME = Pattern.compile("area_[0-9a-f]{32}|" + TURNS_NAME);

    /** Every area's {@link TurnNotice}s. */
    public static final Channel TURNS = new Channel(TURNS_NAME);

    public Channel {
        if (!NAME.matcher(name).matches()) {
            throw new IllegalArgumentException("not a channel of ours: " + name);
        }
    }

    /** The channel {@code areaId}'s batches are sent on. */
    public static Channel ofArea(String areaId) {
        var matcher = UUID_ID.matcher(areaId);
        if (matcher.matches()) {
            return new Channel(PREFIX + matcher.group(1) + matcher.group(2) + matcher.group(3) + matcher.group(4)
                    + matcher.group(5));
        }
        return new Channel(PREFIX + HexFormat.of().formatHex(sha256(areaId), 0, 16));
    }

    private static byte[] sha256(String input) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(input.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("no SHA-256", e);
        }
    }
}
