package com.pessimisticit.scarcity.world.model.rules;

import java.util.Locale;

/** Where a message comes from (docs/log.md, "Messages"); the web client shows one tab per category. */
public enum MessageCategory {
    /** The web client's own: failed requests, the socket. */
    CLIENT,
    /** The server's notices. */
    SERVER,
    /** What happens in an area: the area log. */
    GAME,
    /** Out of character: chat. */
    OOC;

    /** Its name in a message body. */
    public String wire() {
        return name().toLowerCase(Locale.ROOT);
    }
}
