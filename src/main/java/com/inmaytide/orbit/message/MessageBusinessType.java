package com.inmaytide.orbit.message;

import com.inmaytide.orbit.framework.core.enums.BusinessDescriptor;

/** Business object codes published by message. */
public enum MessageBusinessType implements BusinessDescriptor {
    MESSAGE(Codes.MESSAGE);

    /** Java annotations require compile-time constants and cannot call getCode(). */
    public static final class Codes {
        public static final String MESSAGE = "MESSAGE";

        private Codes() {}
    }

    private final String code;

    /** Binds the stable code used by audit annotations to this object type. */
    MessageBusinessType(String code) {
        this.code = code;
    }

    /** Returns the dictionary code used on the wire. */
    @Override
    public String getCode() {
        return code;
    }
}
