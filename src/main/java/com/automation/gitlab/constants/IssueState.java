package com.automation.gitlab.constants;

import com.fasterxml.jackson.annotation.JsonValue;

/** Issue states as returned by the API and accepted by the {@code state} list filter. */
public enum IssueState {
    OPENED, CLOSED, ALL;

    @JsonValue
    public String value() {
        return name().toLowerCase();
    }
}
