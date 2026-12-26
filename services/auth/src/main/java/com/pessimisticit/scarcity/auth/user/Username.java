package com.pessimisticit.scarcity.auth.user;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * A submitted username ({@code value} is null when none was) and its rules; lengths are counted in
 * Unicode code points. {@link #toString} never shows it: people type passwords into the username field.
 */
record Username(String value) {

    private static final int MIN = 3;
    private static final int MAX = 32;
    private static final Pattern ALLOWED = Pattern.compile("[A-Za-z0-9_-]*");

    /** What is wrong with it for registration. */
    List<FieldError> errors() {
        List<FieldError> errors = new ArrayList<>();
        if (value == null) {
            errors.add(new FieldError("username", "is required"));
            return errors;
        }
        int length = value.codePointCount(0, value.length());
        if (length < MIN || length > MAX) {
            errors.add(new FieldError("username", "must be " + MIN + "-" + MAX + " characters long"));
        }
        if (!ALLOWED.matcher(value).matches()) {
            errors.add(new FieldError("username", "may only contain A-Z, a-z, 0-9, '_' and '-'"));
        }
        return errors;
    }

    @Override
    public String toString() {
        return "Username[***]";
    }
}
