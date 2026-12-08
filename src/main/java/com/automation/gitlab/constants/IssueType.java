package com.automation.gitlab.constants;

import com.fasterxml.jackson.annotation.JsonValue;

/** Values of the {@code issue_type} parameter. */
public enum IssueType {
    ISSUE, INCIDENT, TEST_CASE, TASK;

    @JsonValue
    public String value() {
        return name().toLowerCase();
    }
}
