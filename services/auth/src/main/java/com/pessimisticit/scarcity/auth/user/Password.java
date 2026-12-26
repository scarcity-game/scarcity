package com.pessimisticit.scarcity.auth.user;

import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;

/**
 * A submitted password ({@code value} is null when none was) and its rules. {@link #toString} never
 * shows it.
 *
 * <p>{@link #normalized} is the one place passwords are Unicode-normalised (NFKC, NIST SP 800-63B;
 * decision on issue #7). {@link AuthService} normalises every submitted password with it before
 * validating, hashing or verifying it, so no path can skip it. Nothing else is done to the
 * password: no trimming, case folding or stripping. NFKC leaves ASCII unchanged.
 *
 * <p>Lengths are counted in Unicode code points, not UTF-16 units, so an emoji counts as one
 * character. Passwords are additionally limited to 72 UTF-8 bytes because bcrypt ignores
 * everything after byte 72; such passwords are rejected rather than silently truncated. In
 * practice that byte limit is the binding one: 72 ASCII characters, fewer for non-ASCII.
 */
record Password(String value) {

    private static final int MIN = 8;
    private static final int MAX = 128;
    private static final int MAX_BYTES = 72;

    Password normalized() {
        return value == null ? this : new Password(Normalizer.normalize(value, Normalizer.Form.NFKC));
    }

    /** What is wrong with it for registration, as it is: {@link #normalized} is the caller's to apply. */
    List<FieldError> errors() {
        List<FieldError> errors = new ArrayList<>();
        if (value == null) {
            errors.add(new FieldError("password", "is required"));
            return errors;
        }
        if (value.codePoints().anyMatch(cp -> Character.getType(cp) == Character.SURROGATE)) {
            // An unpaired surrogate (e.g. JSON "\ud800") has no UTF-8 encoding.
            errors.add(new FieldError("password", "contains invalid Unicode (unpaired surrogate)"));
            return errors;
        }
        int length = value.codePointCount(0, value.length());
        if (length < MIN || length > MAX) {
            errors.add(new FieldError("password", "must be " + MIN + "-" + MAX + " characters long"));
        }
        if (utf8Length() > MAX_BYTES) {
            errors.add(new FieldError("password",
                    "must be at most " + MAX_BYTES + " bytes when UTF-8 encoded (bcrypt limit)"));
        }
        return errors;
    }

    /** True if bcrypt can hash this password without truncation (and without throwing). */
    boolean fitsBcrypt() {
        return utf8Length() <= MAX_BYTES;
    }

    private int utf8Length() {
        return value.getBytes(StandardCharsets.UTF_8).length;
    }

    @Override
    public String toString() {
        return "Password[***]";
    }
}
