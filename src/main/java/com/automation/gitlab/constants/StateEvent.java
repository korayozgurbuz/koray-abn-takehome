package com.automation.gitlab.constants;

import com.fasterxml.jackson.annotation.JsonValue;

/** Values of the {@code state_event} parameter used to close or reopen an issue. */
public enum StateEvent {
    CLOSE, REOPEN;

    @JsonValue
    public String value() {
        return name().toLowerCase();
    }
}
