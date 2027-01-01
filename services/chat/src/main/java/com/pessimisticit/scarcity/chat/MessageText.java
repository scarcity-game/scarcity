package com.pessimisticit.scarcity.chat;

import java.util.regex.Pattern;

/**
 * A message's text, checked (docs/chat.md): trimmed, tabs and line breaks turned into spaces, 1 to 500 code points,
 * no control characters, unpaired surrogates or bidirectional embeddings, overrides or isolates (which could
 * reorder the line around them), and something to show.
 */
public record MessageText(String value) {

    static final int MAX_CODE_POINTS = 500;
    private static final Pattern BREAKS = Pattern.compile("\\R|\\t");

    static MessageText of(String raw) {
        String spaced = BREAKS.matcher(raw).replaceAll(" ");
        // Before strip, which would drop some control characters at the ends without a word.
        if (spaced.codePoints().anyMatch(MessageText::forbidden)) {
            throw new InvalidTextException("text has a character that may not be sent");
        }
        String text = spaced.strip();
        if (text.codePoints().allMatch(MessageText::blank)
                || text.codePointCount(0, text.length()) > MAX_CODE_POINTS) {
            throw new InvalidTextException("text must be 1 to " + MAX_CODE_POINTS + " characters");
        }
        return new MessageText(text);
    }

    private static boolean forbidden(int codePoint) {
        int type = Character.getType(codePoint);
        return type == Character.CONTROL || type == Character.SURROGATE || reordering(codePoint);
    }

    /** The bidirectional embeddings and overrides, U+202A to U+202E, and isolates, U+2066 to U+2069. */
    private static boolean reordering(int codePoint) {
        return between(codePoint, 0x202A, 0x202E) || between(codePoint, 0x2066, 0x2069);
    }

    private static boolean between(int codePoint, int first, int last) {
        return codePoint >= first && codePoint <= last;
    }

    /** Spaces and invisible format characters. */
    private static boolean blank(int codePoint) {
        return Character.isSpaceChar(codePoint) || Character.getType(codePoint) == Character.FORMAT;
    }

    @Override
    public String toString() {
        return "MessageText";
    }
}
