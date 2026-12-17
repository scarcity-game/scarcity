package com.pessimisticit.scarcity.subscriptions;

/** The {@code type} of a subscription frame received once authenticated. */
enum FrameType {
    PING("ping"),
    SUBSCRIBE("subscribe"),
    UNSUBSCRIBE("unsubscribe"),
    /** A missing type, or one this service doesn't know. */
    UNKNOWN("");

    private final String wireName;

    FrameType(String wireName) {
        this.wireName = wireName;
    }

    /** The frame type named {@code wireName} on the wire; {@link #UNKNOWN} if null or unrecognised. */
    static FrameType of(String wireName) {
        for (FrameType frameType : values()) {
            if (frameType.wireName.equals(wireName)) {
                return frameType;
            }
        }
        return UNKNOWN;
    }
}
