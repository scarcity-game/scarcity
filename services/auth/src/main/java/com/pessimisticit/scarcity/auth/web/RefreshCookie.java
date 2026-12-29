package com.pessimisticit.scarcity.auth.web;

import com.pessimisticit.scarcity.auth.session.RefreshToken;
import java.time.Duration;
import org.springframework.http.ResponseCookie;

/**
 * The cookie a refresh token travels in: only to auth, only over HTTPS, only from our own pages, and out of reach of
 * their scripts. It has no {@code Max-Age}, so it goes with the browser, like the page's own session.
 */
record RefreshCookie(String value) {

    static final String NAME = "scarcity_refresh";

    /** The refresh token in it; null if the request had none. */
    RefreshToken token() {
        return value == null || value.isEmpty() ? null : new RefreshToken(value);
    }

    /** The {@code Set-Cookie} that puts it in the browser. */
    String set() {
        return cookie().build().toString();
    }

    /** The {@code Set-Cookie} that takes any such cookie out of it. */
    static String cleared() {
        return new RefreshCookie("").cookie().maxAge(Duration.ZERO).build().toString();
    }

    private ResponseCookie.ResponseCookieBuilder cookie() {
        return ResponseCookie.from(NAME, value).path("/api/auth").httpOnly(true).secure(true).sameSite("Strict");
    }
}
